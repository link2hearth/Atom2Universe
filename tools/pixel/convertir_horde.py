"""La horde de l'Aventure : gobelins, squelettes et bêtes de guerre du giga pack MutterPixel (packs 008, 010 et 013),
pour l'étage spécial du camp de guerre (comme le cimetière des zombies et la forêt des critters).

    python -I tools/pixel/convertir_horde.py "<dossier Giga pixel pack>" "<dossier des aperçus>" [--ecrire]

Sans --ecrire : seulement les aperçus (un GIF par personnage, notre héros à côté pour juger la taille) et LISTE.txt.
Avec --ecrire, écrit aussi :
    personnages/horde.txt     hd_<perso>_<idle|walk|attack|hurt|death>, cadre commun par perso, ancrés aux pieds ;
    RpgHordeTables.kt         l'image où porte chaque coup.

Chaque animation du pack est une bande d'images carrées de même taille (`..._stripN.png`) : rien à recaler. Les
gobelins et les bêtes sont dessinés sur des cases de 64, les squelettes sur des cases de 32 (le jeu les grandit).
Tous regardent à droite ; le jeu les retourne.
"""
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pxpack  # noqa: E402
from convertir_foozle import REPO, box_of, gif, reach_frame  # noqa: E402

G = "008 Animated Goblins/"
SQ = "010 Animated Skeleton NPC Pack - 3 Undead Enemies (32x32)/"
B = "013 Animated War Beasts 1/"


def strip(folder, prefix, n, hurt=False, idle="idle"):
    anims = [("idle", "%s_%s_strip%d.png" % (prefix, idle, n)), ("walk", "%s_walk_strip%d.png" % (prefix, n)),
             ("attack", "%s_attack_strip%d.png" % (prefix, n))]
    if hurt:
        anims.append(("hurt", "%s_hit_strip%d.png" % (prefix, n)))
    anims.append(("death", "%s_death_strip%d.png" % (prefix, n)))
    return [(a, folder + f) for a, f in anims]


# Du plus petit au plus gros ; le dernier (le warg) est leur chef.
PERSOS = [
    ("squelette", "Squelette", strip(SQ, "spr_Basic_Skeleton", 9, True, idle="Idle")),
    ("archer_os", "Archer d'os", strip(SQ, "spr_Bone_Archer", 7, True)),
    ("squelette_arme", "Squelette en armure", strip(SQ, "spr_Armored_Skeleton", 9, True)),
    ("gob_archer", "Gobelin archer", strip(G, "Goblin_Archer", 9)),
    ("gob_guerrier", "Gobelin guerrier", strip(G, "Goblin_Warrior", 9)),
    ("gob_chaman", "Gobelin chaman", strip(G, "Goblin_Shaman", 9)),
    ("gob_berserker", "Gobelin berserker", strip(G, "Goblin_Berserker", 9)),
    ("lezard", "Lézard mystique", strip(B, "Lizard_Mystic", 9)),
    ("sanglier", "Sanglier archer", strip(B, "Boar_Charger", 9, idle="Idle")),
    ("ravageur", "Ravageur", strip(B, "Spider_Ravager", 9)),
    ("warg", "Warg pillard (chef)", strip(B, "Warg_Raider", 9, idle="Idle")),
]


def cut(png):
    im = Image.open(png).convert("RGBA")
    n = im.width // im.height
    return [im.crop((k * im.height, 0, (k + 1) * im.height, im.height)) for k in range(n)]


def load(pack, anims):
    out = {a: cut(os.path.join(pack, f)) for a, f in anims}
    box = box_of([f for fs in out.values() for f in fs])
    out = {a: [f.crop(box) for f in fs] for a, fs in out.items()}
    rest = box_of(out["idle"])
    return out, ((rest[0] + rest[2]) // 2, rest[3])


def kotlin_table(rows):
    body = ", ".join('"%s" to %d' % (k, v) for k, v in rows)
    return ("package com.Atom2Universe.app.crypto.rpg.ui\n\n"
            "// Écrit par tools/pixel/convertir_horde.py --ecrire : ne pas retoucher à la main.\n\n"
            "/** L'image où porte le coup de chaque monstre de la horde (`hd_<perso>_attack`) : celle où le dessin va le plus loin devant lui. */\n"
            "internal object RpgHordeTables {\n    val HITS = mapOf(%s)\n}\n" % body)


def main():
    pack, out = sys.argv[1], sys.argv[2]
    os.makedirs(out, exist_ok=True)
    write = "--ecrire" in sys.argv
    liste = ["La horde (giga pack MutterPixel, packs 008, 010, 013) : un GIF par personnage, notre héros à gauche pour la taille.",
             "Fait par tools/pixel/convertir_horde.py. Dans le jeu : personnages/horde.txt (étage du camp de guerre de l'Aventure).", ""]
    parts, hits = [], []
    for n, (key, name, anims) in enumerate(PERSOS, 1):
        a, foot = load(pack, anims)
        gif(name, a, foot, os.path.join(out, "%02d %s.gif" % (n, key)))
        size = a["idle"][0].size
        liste.append("%02d %-15s %-24s cadre %d x %d   %s" % (n, key, name, size[0], size[1],
                                                             ", ".join("%s (%d)" % (k, len(v)) for k, v in a.items())))
        parts += [pxpack.encode("hd_%s_%s" % (key, k), v, foot[0], foot[1]) for k, v in a.items()]
        hits.append((key, reach_frame(a["attack"])))
        print(key, size, len(a))
    with open(os.path.join(out, "LISTE.txt"), "w", encoding="utf-8", newline="\r\n") as f:
        f.write("\n".join(liste) + "\n")
    if write:
        k = pxpack.write("personnages/horde", [
            "La horde du camp de guerre : gobelins, squelettes et bêtes de guerre (giga pack MutterPixel, packs 008, 010, 013).",
            "Fait par tools/pixel/convertir_horde.py --ecrire : ne pas modifier à la main.",
            "hd_<perso>_<animation>, cadre commun par perso, ancrés aux pieds, regardent à droite."], parts)
        print("écrit : horde %d Ko" % k)
        ui = os.path.join(REPO, "app", "src", "main", "java", "com", "Atom2Universe", "app", "crypto", "rpg", "ui", "RpgHordeTables.kt")
        with open(ui, "w", encoding="utf-8", newline="\n") as f:
            f.write(kotlin_table(hits))


if __name__ == "__main__":
    main()
