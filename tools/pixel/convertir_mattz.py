"""Les ennemis du pack Mattz (itch.io, acheté le 25/11/2026) pour l'Aventure, style « Nouveaux dessins » : chaque
animation y est une bande PNG (images côte à côte, toutes de la même taille), version à contour. La plupart regardent à
droite dans le pack et sont retournés ; ceux de FACING_LEFT regardent déjà à gauche.

    python -I tools/pixel/convertir_mattz.py "<pack Mattz>"

Écrit `assets/pixel/personnages/mattz_ennemis.txt` (dessins `ge_mz_<clé>_<idle|walk|attack|attack2|hurt|death>`, chaque
animation découpée au plus juste, un point des pieds commun, lus par RpgArt comme ceux de
convertir_gandalf_ennemis.py) et `RpgMattzTables.kt` (l'image où porte chaque coup, ceux qui ont « touché »).
Ils gardent les couleurs du dessin à tous les étages (pas d'habillages).
"""
import math
import os
import sys
from functools import reduce

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)
import pxpack  # noqa: E402

FILE = "personnages/mattz_ennemis"
TABLES = os.path.join(REPO, "app/src/main/java/com/Atom2Universe/app/crypto/rpg/ui/RpgMattzTables.kt")
PAD = 12  # marge autour du cadre, comme les autres ennemis

# clé : (dossier, {animation du jeu : fichier de la bande}). Prairie (sa répartition du 25/11) : six ordinaires, deux
# boss, deux boss en alternance.
FOES = {
    "goblin": ("Goblin 2D Pixel Art v1.1/Sprites/with_outline",
               dict(idle="IDLE", walk="RUN", attack="ATTACK1", attack2="ATTACK2", hurt="HURT", death="DEATH")),
    "satyr": ("Satyr Archer 2D Pixel Art v1.2/New Version/Sprites/outline",
              dict(idle="IDLE", walk="WALK", attack="ATTACK", hurt="HURT", death="DEATH")),
    "harpy": ("Harpy 2D Pixel Art v1.2/New Version/Sprites/outline",
              dict(idle="IDLE", walk="MOVE", attack="ATTACK", hurt="HURT", death="DEATH")),
    "lizard": ("Lizardman 2D Pixel Art v1.2/New Version/Sprites/outline",
               dict(idle="IDLE", walk="WALK", attack="ATTACK 1", attack2="ATTACK 2", hurt="HURT", death="DEATH")),
    "centaur": ("Centaur 2D Pixel Art v1.2/New Version/Sprites/outline",
                dict(idle="IDLE", walk="RUN", attack="ATTACK", hurt="HURT", death="DEATH")),
    "orc": ("Masked Orc 2D Pixel Art/Sprites",
            dict(idle="IDLE", walk="WALK", attack="ATTACK", hurt="HURT", death="DEATH")),
    "minotaur": ("Minotaur 2D Pixel Art v1.1/Sprites/with_outline",
                 dict(idle="IDLE", walk="WALK", attack="ATTACK1", attack2="ATTACK2", hurt="HURT", death="DEATH")),
    "cyclops": ("Cyclops 2D Pixel Art v1.2/New Version/Sprites/outline",
                dict(idle="IDLE", walk="WALK", attack="ATTACK 1", attack2="ATTACK 2", hurt="HURT", death="DEATH")),
    "gryphon": ("Gryphon 2D Pixel Art v1.2/NEW VERSION/Sprites/with_outline",
                dict(idle="IDLE", walk="MOVE", attack="ATTACK 1", attack2="ATTACK 2", hurt="HURT", death="DEATH")),
    "golem": ("Stone Golem 2D Pixel Art v1.2/new version/Sprites/outline",
              dict(idle="IDLE", walk="WALK", attack="ATTACK", hurt="HURT", death="DEATH")),
    # Sa demande du 25/11 (soir) : le reste du pack en alternance dans la Prairie. Boss : le chevalier (épée enchantée
    # sous la moitié de sa vie : `knight2`, qui ouvre par l'enchantement de l'épée, `intro`), le loup-garou (il attend en
    # homme, `wait`, et se transforme au début du combat, `intro`), le chevalier géant, le dragon, le démon.
    "knight": ("FULL_Knight 2D Pixel Art v1.2/Sprites/Standard Sword",
               dict(idle="IDLE", walk="WALK", attack="ATTACK 1", attack2="ATTACK 3", hurt="HURT", death="DEATH")),
    "knight2": ("FULL_Knight 2D Pixel Art v1.2/Sprites/Buffed Sword/glow",
                dict(idle="IDLE", walk="WALK", attack="ATTACK 1", attack2="ATTACK 3", hurt="HURT", death="DEATH",
                     intro="BUFFF SWORD")),
    "werewolf": ("Werewolf 2D Pixel Art/Sprites/outline",
                 dict(idle="IDLE", walk="RUN", attack="ATTACK1", attack2="ATTACK2", hurt="HURT", death="DEATH",
                      wait="IDLE HUMAN", intro="TRANSFORMATION")),
    "hugeknight": ("Huge Knight 2D Pixel Art/Sprites/outline",
                   dict(idle="IDLE", walk="WALK", attack="ATTACK", hurt="HURT", death="DEATH")),
    "dragon": ("Dragon 2D Pixel Art v1.2/Sprites/with_outline",
               dict(idle="IDLE", walk="RUN", attack="ATTACK 1", attack2="ATTACK 2", hurt="HURT", death="DEATH")),
    # Le démon vole dans ses coups et son « touché » : son repos et sa marche sont donc son vol (FLYING), pas son IDLE
    # posé au sol, 25 px plus bas (il sautait d'une animation à l'autre, sa remarque du 26/11).
    "demon": ("Demon Boss 2D Pixel Art/Sprites/with_outline",
              dict(idle="FLYING", walk="FLYING", attack="ATTACK", hurt="HURT", death="DEATH")),
    "kobold": ("FULL_Kobold Warrior 2D Pixel Art/Sprites/with_outline",
               dict(idle="IDLE", walk="RUN", attack="ATTACK 1", attack2="ATTACK 3", hurt="HURT", death="DEATH")),
    "dwarf": ("Dwarf Warrior 2D Pixel Art v1.2/New Version/Sprites/outline",
              dict(idle="IDLE", walk="RUN", attack="ATTACK", hurt="HURT", death="DEATH")),
    "wizard": ("Wizard 2D Pixel Art v2.0/Sprites/with_outline",
               dict(idle="IDLE", walk="WALK", attack="MELEE ATTACK", attack2="RANGED ATTACK", hurt="HURT", death="DEATH")),
    "pyro": ("Pyromancer 2D Pixel Art v1.2/New Version/Sprites/outline",
             dict(idle="IDLE", walk="WALK", attack="ATTACK", hurt="HURT", death="DEATH")),
    "witch": ("Witch/Sprite", dict(idle="IDLE", walk="MOVE", attack="ATTACK", hurt="HURT", death="DEATH")),
    "babydragon": ("Baby Dragon 2D Pixel Art/Sprites/outline",
                   dict(idle="IDLE", walk="MOVE", attack="ATTACK", hurt="HURT", death="DEATH")),
    "imp": ("Imp 2D Pixel Art v1.2/Sprites/outline", dict(idle="IDLE", walk="MOVE", attack="ATTACK", hurt="HURT", death="DEATH")),
    "skeleton": ("Skeleton Warrior  2D Pixel Art v1.1/Sprites/with_outline",
                 dict(idle="IDLE", walk="WALK", attack="ATTACK 1", attack2="ATTACK 2", hurt="HURT", death="DEATH")),
    "skelmage": ("Skeleton Mage 2D Pixel Art/Sprites/outline",
                 dict(idle="IDLE", walk="WALK", attack="ATTACK", hurt="HURT", death="DEATH")),
    "poisonskull": ("Poison Skull 2D Pixel Art v1.2/New Version/Sprites/outline",
                    dict(idle="IDLE", walk="WALK", attack="ATTACK", hurt="HURT", death="DEATH")),
    "eye": ("Flying Eye 2D Pixel Art/Sprites/outline", dict(idle="MOVE", walk="MOVE", attack="ATTACK", hurt="HURT", death="DEATH")),
    "gargoyle": ("Gargoyle 2D Pixel Art v1.2/New Version/Sprites/outline",
                 dict(idle="IDLE", walk="MOVE", attack="ATTACK 1", attack2="ATTACK 2", hurt="HURT", death="DEATH")),
    "mimic": ("Mimic 2D Pixel Art v1.2/New Version/Sprites/outline",
              dict(idle="IDLE", walk="WALK", attack="ATTACK", hurt="HURT", death="DEATH")),
    "medusa": ("Medusa V2.0/Sprite", dict(idle="IDLE", walk="MOVE", attack="ATTACK1", attack2="ATTACK2", hurt="HURT", death="DEATH")),
    "cerberus": ("Cerberus 2D Pixel Art v1.2/New Version/Sprites/outline",
                 dict(idle="IDLE", walk="RUN", attack="ATTACK", hurt="HURT", death="DEATH")),
    "horseman": ("Headless Horseman 2D Pixel Art/Sprites/outline",
                 dict(idle="IDLE", walk="RUN", attack="ATTACK", hurt="HURT", death="DEATH")),
}
# `wait` : son repos pendant la marche, à la place de `walk` ; `intro` : jouée une fois au début du combat (ou, pour un
# second dessin, quand il prend la place du premier).
ORDER = ["idle", "walk", "attack", "attack2", "hurt", "death", "wait", "intro"]
# Ceux qui regardent déjà à gauche dans le pack (vus sur la tablette le 25/11, puis sur une planche de leurs coups) :
# pas retournés.
FACING_LEFT = {"goblin", "harpy", "orc", "cyclops", "golem", "wizard", "pyro", "witch", "babydragon", "skeleton",
               "poisonskull", "gargoyle", "medusa", "horseman", "dragon", "demon", "dwarf"}
# L'image où porte le coup, choisie à l'œil quand « le plus en avant » se trompe (la flèche lâchée, le rayon de l'œil,
# l'arc blanc de l'arme) : (premier coup, second coup).
# Ceux qui volent et tombent au sol en mourant : chaque image de leur mort est remontée de ce qu'elle passerait sous le
# point des pieds (le bas de leur vol), pour que le corps se pose sur le sol de la bande (le dessin n'est pas touché).
LANDS = {"demon"}
HIT_AT = {"goblin": (3, 3), "satyr": (7, None), "harpy": (5, None), "minotaur": (3, 2), "cyclops": (9, 10),
          "gryphon": (4, 2), "golem": (10, None), "orc": (2, None)}


def empty_col(img, x):
    a = img.getchannel("A")
    return all(a.getpixel((x, y)) == 0 for y in range(img.height))


def frame_width(strips):
    """La largeur d'une image : le plus grand diviseur commun des bandes, coupé tant que toutes les coupures tombent
    dans du vide et qu'aucun morceau n'est vide."""
    g = reduce(math.gcd, [s.width for s in strips])
    best = g
    for k in range(2, 40):
        if g % k:
            continue
        w = g // k
        if w < strips[0].height * .35:
            break
        ok = True
        for s in strips:
            for x0 in range(0, s.width, w):
                if s.crop((x0, 0, x0 + w, s.height)).getbbox() is None:
                    ok = False
                if x0 and not (empty_col(s, x0) or empty_col(s, x0 - 1)):
                    ok = False
                if not ok:
                    break
            if not ok:
                break
        if ok:
            best = w
    return best


def solid(img):
    return img.getchannel("A").point(lambda a: 255 if a > 8 else 0).getbbox()


def box_of(frames):
    b = None
    for f in frames:
        s = solid(f)
        if s:
            b = s if b is None else (min(b[0], s[0]), min(b[1], s[1]), max(b[2], s[2]), max(b[3], s[3]))
    return b


def land(img, fy):
    """L'image remontée (sans être touchée) de ce que son dessin passe sous la ligne [fy]."""
    up = max(0, solid(img)[3] - fy) if solid(img) else 0
    if not up:
        return img
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    out.paste(img.crop((0, up, img.width, img.height)), (0, 0))
    return out


def load(pack, key):
    folder, files = FOES[key]
    strips = {a: Image.open(os.path.join(pack, folder, f + ".png")).convert("RGBA") for a, f in files.items()}
    w = frame_width(list(strips.values()))
    anims = {}
    for a in ORDER:
        if a in strips:
            s = strips[a]
            fs = [s.crop((x, 0, x + w, s.height)) for x in range(0, s.width - w + 1, w)]
            if key not in FACING_LEFT:
                fs = [f.transpose(Image.FLIP_LEFT_RIGHT) for f in fs]
            anims[a] = [f for f in fs if f.getbbox()]
    return anims


def export(pack):
    parts, hits, hits2, hurt = [], {}, {}, []
    for k in FOES:
        anims = load(pack, k)
        rest = box_of(anims["idle"])
        # Les pieds : sous le milieu de son repos, au même endroit pour toutes ses animations ; chacune est découpée
        # au plus juste (les grands coups du cyclope ou du golem ne grossissent pas son repos).
        fx, fy = (rest[0] + rest[2]) // 2, rest[3]
        for a, fs in anims.items():
            if a == "death" and k in LANDS:
                fs = [land(f, fy) for f in fs]
            box = box_of(fs)
            box = (box[0] - PAD, box[1] - PAD, box[2] + PAD, box[3] + PAD)
            parts.append(pxpack.encode("ge_mz_%s_%s" % (k, a), [f.crop(box) for f in fs], fx - box[0], fy - box[1],
                                       rest=(rest[2] - rest[0], rest[3] - rest[1])))

        def reach(att):
            return min(range(len(att)), key=lambda i: (solid(att[i]) or (10 ** 6, 0, 0, 0))[0])  # le plus en avant
        fixed = HIT_AT.get(k, (None, None))
        hits[k] = reach(anims["attack"]) if fixed[0] is None else fixed[0]
        if "attack2" in anims:
            hits2[k] = reach(anims["attack2"]) if fixed[1] is None else fixed[1]
        if "hurt" in anims:
            hurt.append(k)
        print("%-9s %s repos %dx%d, coup à l'image %d" % (k, {a: len(fs) for a, fs in anims.items()},
                                                          rest[2] - rest[0], rest[3] - rest[1], hits[k]), flush=True)
    kb = pxpack.write(FILE, ["Les ennemis du pack Mattz (style « Nouveaux dessins » de l'Aventure).",
                             "Fait par tools/pixel/convertir_mattz.py : ne pas modifier à la main.",
                             "ge_mz_<ennemi>_<idle|walk|attack|attack2|hurt|death>, regardent à gauche."], parts)
    q = lambda k: '"mz_%s"' % k  # noqa: E731
    lines = ["package com.Atom2Universe.app.crypto.rpg.ui", "",
             "/** Fait par tools/pixel/convertir_mattz.py : ne pas modifier à la main. */",
             "internal object RpgMattzTables {",
             "    /** L'image de son coup où il porte (celle où il va le plus loin vers le héros). */",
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
