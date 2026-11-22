"""Écrit les noms des pièces de l'Aventure, un par dessin, d'après le tableau des noms.

    python -I tools/rpg/ecrire_noms.py "<noms.csv>"

Le tableau (UTF-8, séparateur « ; », colonnes dessin ; monde ; emplacement ; ensemble ; nom_fr ; nom_en) est tenu à
part, avec ses ensembles et ses planches : Documents NON commit du projet\\Atom2Universe\\idle_rpg\\noms_objets\\
(le modifier par son outils\\ensembles.py puis construire.py).

Écrit app/src/main/res/values/strings_rpg_items.xml (anglais) et values-fr/strings_rpg_items.xml (français) : un
tableau rpg_item_names_<n> par emplacement du jeu, n = rang dans RpgSlot (arme, casque, armure, bottes, bouclier,
gants, anneau, amulette). Ses noms sont dans l'ordre des dessins de cet emplacement tel que RpgArt.designs le
construit : par modèle (0 à 4), puis par numéro ; pour l'amulette, à chaque modèle les pendentifs puis les livres.
Le jeu prend le nom d'une pièce au même rang que son dessin (RpgArt.designIndex).

Le script vérifie que chaque dessin de objets/equipement.txt a un nom, et chaque nom un dessin.
"""
import csv
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
MAIN = os.path.join(HERE, "..", "..", "app", "src", "main")
PACK = os.path.join(MAIN, "assets", "pixel", "objets/equipement.txt")
OUT = {"en": os.path.join(MAIN, "res", "values", "strings_rpg_items.xml"),
       "fr": os.path.join(MAIN, "res", "values-fr", "strings_rpg_items.xml")}

# Les emplacements dans l'ordre de RpgSlot, et les pièces du pack qui y vont (l'amulette reçoit aussi les livres).
SLOTS = [["weapon"], ["hat"], ["body"], ["boots"], ["shield"], ["gloves"], ["ring"], ["amulet", "book"]]
MODELS = 5


def designs(pack, pieces):
    """Les dessins d'un emplacement, dans l'ordre de RpgArt.designs."""
    out = []
    for model in range(MODELS):
        for piece in pieces:
            k = 0
            while "item_%s_%d_%d" % (piece, model, k) in pack:
                out.append("item_%s_%d_%d" % (piece, model, k))
                k += 1
    return out


def android(text):
    """Un texte tel qu'une ressource Android le veut : antislash, apostrophes et guillemets échappés, XML sûr."""
    text = text.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"')
    text = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    if text[:1] in ("@", "?"):
        text = "\\" + text
    return text


def main():
    with open(PACK, encoding="utf-8") as f:
        pack = set(re.findall(r"^@(item_\w+)", f.read(), re.M))
    with open(sys.argv[1], encoding="utf-8-sig", newline="") as f:
        rows = list(csv.DictReader(f, delimiter=";"))
    names = {r["dessin"]: (r["nom_fr"].strip(), r["nom_en"].strip()) for r in rows}
    missing = sorted(pack - set(names))
    extra = sorted(set(names) - pack)
    if missing or extra:
        raise SystemExit("sans nom : %s\nsans dessin : %s" % (missing[:10], extra[:10]))
    for lang, column in (("fr", 0), ("en", 1)):
        seen = {}
        for d, pair in names.items():
            if not pair[column]:
                raise SystemExit("%s : nom %s vide" % (d, lang))
            if pair[column] in seen:
                raise SystemExit("%s : « %s » déjà pris par %s" % (lang, pair[column], seen[pair[column]]))
            seen[pair[column]] = d
    for lang, column in (("fr", 0), ("en", 1)):
        lines = ['<?xml version="1.0" encoding="utf-8"?>',
                 "<!-- Les noms des pièces de l'Aventure, un par dessin : écrit par tools/rpg/ecrire_noms.py, ne pas retoucher à la main. -->",
                 "<resources>"]
        total = 0
        for slot, pieces in enumerate(SLOTS):
            order = designs(pack, pieces)
            total += len(order)
            lines.append('    <string-array name="rpg_item_names_%d">' % slot)
            for d in order:
                lines.append("        <item>%s</item>" % android(names[d][column]))
            lines.append("    </string-array>")
        lines.append("</resources>")
        with open(OUT[lang], "w", encoding="utf-8", newline="\n") as f:
            f.write("\n".join(lines) + "\n")
        print("%s : %d noms -> %s" % (lang, total, os.path.relpath(OUT[lang], os.path.join(HERE, "..", ".."))))


if __name__ == "__main__":
    main()
