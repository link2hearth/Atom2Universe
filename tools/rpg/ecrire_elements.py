"""Donne son élément, et parfois son pouvoir, à chaque dessin de pièce de l'Aventure, d'après son nom.

    python -I tools/rpg/ecrire_elements.py "<noms.csv>" [resume.txt]

Le tableau des noms (dessin ; monde ; emplacement ; ensemble ; nom_fr ; nom_en) est celui de
Documents NON commit du projet\\Atom2Universe\\idle_rpg\\noms_objets\\. L'élément se décide ici : par ensemble
(ENSEMBLES) ou, pour une pièce sans ensemble, par dessin (SEULES). Les pièces de la Prairie n'en ont pas : les
éléments commencent à la zone 2.

Écrit app/src/main/java/com/Atom2Universe/app/crypto/rpg/ui/RpgItemElements.kt : pour chaque emplacement du jeu
(rang dans RpgSlot), une suite de chiffres dans l'ordre des dessins de RpgArt.designs (le même que celui des noms,
voir ecrire_noms.py) : 0 aucun, 1 feu, 2 plante, 3 eau, 4 foudre, 5 ombre, 6 terre (rangs de RpgElement).

Il écrit aussi, pour chaque dessin, le pouvoir que son nom impose à une Légendaire (POUVOIRS : un mot du nom, les
pouvoirs voulus ; le premier que la famille de l'emplacement et l'élément de la pièce permettent est pris) : une
lettre par dessin, A pour le premier pouvoir de RpgPower, ou un tiret quand le nom n'impose rien (le jeu choisit
alors d'après le dessin, RpgRules.designPower).

[resume.txt] : la liste lisible, élément par élément, puis les pouvoirs imposés, pour relecture.
"""
import csv
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
MAIN = os.path.join(HERE, "..", "..", "app", "src", "main")
PACK = os.path.join(MAIN, "assets", "pixel", "objets/equipement.txt")
OUT = os.path.join(MAIN, "java", "com", "Atom2Universe", "app", "crypto", "rpg", "ui", "RpgItemElements.kt")

SLOTS = [["weapon"], ["hat"], ["body"], ["boots"], ["shield"], ["gloves"], ["ring"], ["amulet", "book"]]
MODELS = 5
MODEL = os.path.join(MAIN, "java", "com", "Atom2Universe", "app", "crypto", "rpg", "engine", "RpgModel.kt")
# La stat de base de chaque emplacement (RpgSlot) : c'est la famille de ses pouvoirs.
FAMILLES = ["ATTACK", "DEFENSE", "HEALTH", "HEALTH", "DEFENSE", "ATTACK", "ATTACK", "HEALTH"]
ELEMENTS = ["NONE", "FIRE", "PLANT", "WATER", "BOLT", "SHADOW", "EARTH"]
F, P, E, L, O, T = 1, 2, 3, 4, 5, 6
NOMS = {0: "aucun", F: "Feu", P: "Plante", E: "Eau", L: "Foudre", O: "Ombre", T: "Terre"}

# Feu : forge, soleil, dragons. Plante : bois, bêtes, venin. Eau : glace, mer, lune, brume.
# Foudre : orage, ciel, astres, sacré, mécanique. Ombre : mort, nuit, maléfices. Terre : pierre, métal, guerriers et rois.
ENSEMBLES = {
    # Forêt
    "foret_preux": T, "foret_belladone": P, "foret_loup": P, "foret_runique": T, "foret_croquemitaine": O,
    "foret_lune": E, "foret_vampire": O, "foret_maraudeur": T, "foret_sorciere": O, "foret_malefice": O,
    "foret_araignee": P, "foret_ossuaire": O, "foret_drakkar": E, "foret_nuit": O, "foret_bucheron": P,
    "foret_chevalier_noir": O, "foret_corbeau": L, "foret_nain": T, "foret_ecuyer": T, "foret_taureau": T,
    "foret_sentinelle": T, "foret_crypte": O, "foret_chasseur": P, "foret_arpenteur": P, "foret_ours": P,
    "foret_pelerin": L, "foret_croquemort": O, "foret_druide": P, "foret_mousse": P, "foret_venin": P,
    # Grotte
    "grotte_filon": T, "grotte_necromant": O, "grotte_gouffre": O, "grotte_mineur": T, "grotte_goule": O,
    "grotte_devin": L, "grotte_catacombe": O, "grotte_lion_argent": T, "grotte_aigle_bleu": L, "grotte_lac_gele": E,
    "grotte_echo": L, "grotte_abysses": E, "grotte_profondeurs": T, "grotte_astrologue": L, "grotte_griffon": L,
    "grotte_cristal": E, "grotte_lune_noire": O, "grotte_enclume": F, "grotte_obsidienne": F, "grotte_amethyste": O,
    "grotte_templier": L, "grotte_bouc_noir": O, "grotte_croise": L, "grotte_contrebandier": O,
    "grotte_ombre_ailee": O, "grotte_traqueur": P, "grotte_envouteur": O, "grotte_alchimiste": F,
    # Désert
    "desert_simoun": F, "desert_canopus": L, "desert_momie": O, "desert_sobek": E, "desert_automate": L,
    "desert_thot": L, "desert_cesar": T, "desert_mirage": E, "desert_sirius": L, "desert_assassin": O,
    "desert_vizir": T, "desert_oasis": E, "desert_horus": L, "desert_alexandre": T, "desert_ra": F,
    "desert_paladin": L, "desert_seth": O, "desert_archange": L, "desert_cobra": P, "desert_roi_dunes": T,
    "desert_ramses": F, "desert_hannibal": T, "desert_nomade": F, "desert_chamelier": T, "desert_legionnaire": T,
    "desert_spartacus": F, "desert_hospitalier": L, "desert_cleopatre": E, "desert_voie_lactee": L,
    "desert_source": E,
    # Glace
    "glace_odin": O, "glace_achille": T, "glace_charlemagne": T, "glace_roland": T, "glace_jormungand": E,
    "glace_susanoo": L, "glace_baldr": L, "glace_valkyrie": L, "glace_heimdall": L, "glace_thor": L,
    "glace_jeanne": F, "glace_jupiter": L, "glace_polaris": E, "glace_amaterasu": F, "glace_muspelheim": F,
    "glace_loki": O, "glace_freyja": P, "glace_surtr": F, "glace_yggdrasil": P, "glace_fafnir": F,
    "glace_nidhogg": O, "glace_coeur_lion": T, "glace_mars": F, "glace_hadrien": T, "glace_saturne": T,
    "glace_hel": O,
    # Volcan
    "volcan_neant": O, "volcan_infini": L, "volcan_orion": L, "volcan_nebuleuse": L, "volcan_hades": O,
    "volcan_aphrodite": E, "volcan_tiamat": E, "volcan_phenix": F, "volcan_vulcain": F, "volcan_promethee": F,
    "volcan_gengis": T, "volcan_puissance": L, "volcan_basilic": P, "volcan_roi_dragon": F, "volcan_iris": E,
    "volcan_leonidas": T, "volcan_hephaistos": F, "volcan_goliath": T, "volcan_trou_noir": O,
    "volcan_andromede": L, "volcan_attila": T, "volcan_apocalypse": F, "volcan_typhon": L, "volcan_anubis": O,
    "volcan_chronos": T, "volcan_zeus": L, "volcan_eternite": O, "volcan_camazotz": O, "volcan_cerbere": O,
    "volcan_cyclope": T, "volcan_hecate": O, "volcan_poseidon": E, "volcan_atlantide": E,
}

SEULES = {
    # Forêt
    "weapon_0_21": P, "weapon_1_8": E, "hat_1_2": P, "hat_1_10": T, "hat_1_16": F, "body_1_2": O, "body_1_11": T,
    "body_1_13": P, "boots_0_21": L, "shield_1_1": E, "shield_1_15": T, "gloves_0_30": P, "gloves_0_34": T,
    "gloves_1_1": P, "gloves_1_3": T, "gloves_1_8": P, "ring_0_25": L, "ring_1_1": O, "ring_1_4": O,
    "ring_1_16": O, "ring_1_17": P, "book_1_2": E, "book_1_4": P, "book_1_5": P, "book_1_13": P,
    # Grotte
    "weapon_1_23": E, "weapon_2_2": E, "weapon_2_7": O, "weapon_2_12": T, "hat_2_5": T, "hat_2_8": L,
    "hat_2_12": T, "body_1_17": F, "body_1_23": L, "body_1_26": T, "boots_1_11": P, "shield_1_19": E,
    "shield_1_21": T, "shield_2_2": F, "shield_2_12": L, "shield_2_13": E, "gloves_1_19": P, "gloves_1_26": E,
    "gloves_2_5": L, "ring_1_24": O, "ring_1_28": E, "ring_1_29": L, "ring_2_13": L, "book_1_20": T,
    "book_1_22": F, "book_2_5": O,
    # Désert
    "weapon_2_25": F, "weapon_3_6": L, "weapon_3_7": L, "body_3_3": T, "boots_2_8": L, "boots_2_14": E,
    "shield_2_14": T, "shield_2_15": T, "shield_3_0": T, "shield_3_2": T, "shield_3_4": F, "ring_3_4": P,
    "ring_3_6": L, "ring_3_7": L, "ring_3_8": L, "book_2_12": L, "book_2_16": F,
    # Glace
    "weapon_3_12": L, "weapon_3_13": E, "weapon_4_0": T, "body_3_24": T, "boots_3_6": P, "boots_3_12": P,
    "boots_3_19": L, "shield_3_17": T, "shield_3_21": F, "shield_3_25": T, "shield_4_1": E, "gloves_3_5": E,
    "gloves_3_15": E, "gloves_3_16": E, "ring_3_9": T, "ring_3_11": T, "ring_3_12": T, "book_4_3": O,
    "book_4_6": E, "book_4_8": L,
    # Volcan
    "hat_4_7": E, "body_4_19": O, "boots_4_11": L, "shield_4_12": L, "shield_4_13": F, "shield_4_14": L,
    "shield_4_24": E, "gloves_4_13": P, "gloves_4_19": E, "gloves_4_22": L, "gloves_4_25": L, "gloves_4_28": O,
    "gloves_4_30": F, "ring_4_13": O, "ring_4_22": T, "book_4_16": T, "book_4_26": T,
}


# Un mot du nom français (expression régulière, sans tenir compte de la casse) : les pouvoirs qu'il appelle, par
# ordre de préférence. Le premier permis par l'emplacement et l'élément de la pièce est retenu.
POUVOIRS = [
    (r"\bThor\b|Zeus|Jupiter|Perun|Raijin|éclair|Baal|Susanoo|Typhon", ["SHOCK", "STORM"]),
    (r"phénix|Bénou", ["PHOENIX", "BURN", "FEAST"]),
    (r"Vulcain|Héphaïstos|Prométhée|Surtr|Muspelheim|dragon|magma|supernova|Fafnir|djinn|Antarès|Amaterasu|\bRâ\b", ["BURN"]),
    (r"vampire|goule|Camazotz|vorace", ["FEAST", "HARVEST"]),
    (r"berserker|taureau|\bours\b|Attila|Gengis|\bMars\b|Bellone|ogre|cyclope|Béhémoth", ["BERSERK", "FURY"]),
    (r"assassin|bourreau|Anubis|Thanatos|Hadès|\bHel\b|Néant|Apocalypse|trou noir", ["EXECUTE", "HARVEST"]),
    (r"chasseur|traqueur|Persée|\bTyr\b|Goliath|Achille|Roland|paladin|templier|croisé|Némée|garde-chasse", ["SLAYER", "BARRIER"]),
    (r"mineur|filon|puisatier|galerie|nain|Andvari|Midas|profondeurs", ["PROSPECT", "STONE"]),
    (r"Thot|Mímir|astrologue|devin|Merlin|Huginn|Odin|Salomon|Atlas|apothicaire|alchimiste|Maât|Chronos|horloger", ["SCHOLAR"]),
    (r"César|Alexandre|Charlemagne|Hannibal|\broi\b|Ramsès|Léonidas|légionnaire|jarl|valkyrie|Spartacus|Jeanne|héraut|Cœur de Lion",
     ["COMMANDER", "SLAYER", "BARRIER"]),
    (r"simoun|brise|Borée|drakkar|nomade|éclaireur|arpenteur|farfadet|comète|chamelier|pèlerin|explorateur|voyageur", ["HASTE"]),
    (r"épines|ronce|oursin|ortie|araignée|venin|cobra|basilic|scorpion|Méduse", ["THORNS"]),
    (r"enclume|Hadrien|sentinelle|geôlier|sphinx|égide|Babylone|Carthage|gargouille|Heimdall|Atlantide", ["BARRIER", "STONE"]),
    (r"mirage|brume|spectre|ombre|rônin|Loki|bouffon|Momus|contrebandier|maraudeur|corbeau", ["DODGE", "OVERKILL"]),
    (r"sultan|Cléopâtre|vizir|Crésus|Sobek|Aphrodite|Vénus|Freyja", ["GREED"]),
    (r"druide|Yggdrasil|mousse|racines|lichen|Perséphone|Alfheim", ["REGROWTH", "FEAST"]),
    (r"glac|gel|banquise|toundra|flocon|zéro absolu|Grand Nord|Polaris", ["FROST"]),
    (r"infini|éternité|puissance|Orion|nébuleuse|Andromède|Sirius|Canopus|Véga|Uranus|Grande Ourse|Voie lactée", ["STORM", "FURY"]),
    (r"loup|griffon|aigle|épervier|Horus|lion", ["DOUBLE", "FURY"]),
]


def pouvoirs_du_jeu():
    """Les pouvoirs de RpgPower, dans l'ordre : (nom, famille, élément)."""
    with open(MODEL, encoding="utf-8") as f:
        src = f.read()
    body = src[src.index("enum class RpgPower"):]
    body = body[:body.index("companion object")]
    found = re.findall(r"^\s+([A-Z]+)\(([\d.]+), RpgStat\.([A-Z]+), ([\d.]+)(?:, RpgElement\.([A-Z]+))?\)", body, re.M)
    return [(m[0], m[2], m[4] or "NONE") for m in found]


def pouvoir_du_nom(nom, slot, element, jeu):
    """Le rang du pouvoir que ce nom impose à cet emplacement, ou -1."""
    for motif, voulus in POUVOIRS:
        if not re.search(motif, nom, re.I):
            continue
        for voulu in voulus:
            for k, (name, famille, elem) in enumerate(jeu):
                if name == voulu and famille == FAMILLES[slot] and elem in ("NONE", ELEMENTS[element]):
                    return k
    return -1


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


def main():
    with open(PACK, encoding="utf-8") as f:
        pack = set(re.findall(r"^@(item_\w+)", f.read(), re.M))
    with open(sys.argv[1], encoding="utf-8-sig", newline="") as f:
        rows = list(csv.DictReader(f, delimiter=";"))
    element = {}
    names = {}
    for r in rows:
        d = r["dessin"]
        names[d] = r["nom_fr"].strip()
        if int(r["monde"]) == 0:
            element[d] = 0
        elif r["ensemble"]:
            if r["ensemble"] not in ENSEMBLES:
                raise SystemExit("ensemble sans élément : %s" % r["ensemble"])
            element[d] = ENSEMBLES[r["ensemble"]]
        else:
            key = d[len("item_"):]
            if key not in SEULES:
                raise SystemExit("pièce seule sans élément : %s (%s)" % (key, names[d]))
            element[d] = SEULES[key]
    missing = sorted(pack - set(element))
    if missing:
        raise SystemExit("dessins sans ligne dans le tableau : %s" % missing[:10])
    lines = ["package com.Atom2Universe.app.crypto.rpg.ui", "",
             "/**",
             " * L'élément de chaque dessin de pièce, d'après son nom : écrit par tools/rpg/ecrire_elements.py, ne pas",
             " * retoucher à la main. Une suite de chiffres par emplacement (rang dans RpgSlot), dans l'ordre des dessins de",
             " * [RpgArt.designIndex] : le rang de l'élément dans RpgElement (0 : aucun). [POWERS] : de même, le pouvoir que",
             " * le nom du dessin impose (A : le premier de RpgPower, B le suivant…), ou un tiret quand il n'en impose pas.",
             " */",
             "internal object RpgItemElements {",
             "    val CODES = arrayOf("]
    jeu = pouvoirs_du_jeu()
    if len(jeu) < 9:
        raise SystemExit("RpgPower illisible dans RpgModel.kt")
    imposed = []
    forced = []
    count = [[0] * 7 for _ in SLOTS]
    for slot, pieces in enumerate(SLOTS):
        order = designs(pack, pieces)
        code = "".join(str(element[d]) for d in order)
        for d in order:
            count[slot][element[d]] += 1
        lines.append('        "%s",' % code)
        row = ""
        for d in order:
            k = pouvoir_du_nom(names[d], slot, element[d], jeu)
            row += chr(ord("A") + k) if k >= 0 else "-"
            if k >= 0:
                forced.append("%s : %s" % (names[d], jeu[k][0]))
        imposed.append(row)
    lines += ["    )", "    val POWERS = arrayOf("]
    lines += ['        "%s",' % row for row in imposed]
    lines += ["    )", "}", ""]
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines))
    print("écrit", os.path.normpath(OUT))
    print("emplacement : " + " ".join("%7s" % NOMS[k] for k in range(7)))
    for slot, pieces in enumerate(SLOTS):
        print("%11s : " % pieces[0] + " ".join("%7d" % n for n in count[slot]))
    if len(sys.argv) > 2:
        with open(sys.argv[2], "w", encoding="utf-8") as f:
            for k in range(1, 7):
                f.write("== %s ==\n" % NOMS[k])
                for w in range(1, 6):
                    got = [names[r["dessin"]] for r in rows if int(r["monde"]) == w and element[r["dessin"]] == k]
                    f.write("  monde %d (%d) : %s\n" % (w + 1, len(got), ", ".join(got)))
            f.write("== Pouvoirs imposés par le nom (%d) ==\n" % len(forced))
            for line in forced:
                f.write("  %s\n" % line)


if __name__ == "__main__":
    main()
