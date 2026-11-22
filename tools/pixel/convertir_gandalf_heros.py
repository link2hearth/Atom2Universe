"""Les deux héros de l'Aventure en pièces de personnage, d'après le pack GandalfHardcore (style « Nouveaux dessins »).

    python -I tools/pixel/convertir_gandalf_heros.py "<pack GandalfHardcore>" ["<dossier des planches de contrôle>"]

Le pack dessine ses personnages en calques superposés (peau, cheveux, habits, casque, épée, cape…), tous sur la même
grille de cases de 80 × 64, sept animations par planche. On en garde quatre, celles que joue la bande : l'attente,
la course, le coup d'épée (avec sa traînée) et la chute (touché, puis à terre). Chaque calque devient un dessin
`gh_<calque>_<animation>` de personnages/gandalf_heros.txt ; toutes les animations d'un même nom ont la même case
(recadrée sur ce que tous les calques occupent), si bien que le jeu les empile sans rien recaler.

Les coiffes (casques, chapeaux, masques : HEADGEAR) qui n'existent que pour l'un des deux sont posées sur la tête de
l'autre, décalées image par image (la tête de la femme est un pixel plus bas et ses poses diffèrent un peu).

Écrit aussi app/src/main/java/com/Atom2Universe/app/crypto/rpg/ui/RpgPieceTables.kt : pour chaque dessin de casque et
d'armure du jeu, le calque à porter, choisi d'après le premier mot de son nom français (Heaume, Capuche, Robe…), et
la valeur moyenne de chaque calque (le jeu le recolore en gardant ses ombres et ses lumières).
"""
import colorsys
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pxpack  # noqa: E402
from PIL import Image  # noqa: E402

PACK = sys.argv[1]
CONTROLE = sys.argv[2] if len(sys.argv) > 2 else None
REPO = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
CW, CH = 80, 64
CAP = "GandalfHardcore Character Asset Pack/"
HAND = "GandalfHardcore 36x Hand Items/GandalfHardcore 35x Hand Items/"
HATS = "GandalfHardcore 41x Hats/Male Hat/"

# (nom dans le jeu, rangée de la planche, nombre d'images). « _crouch » et « _air » (l'élan et le saut du pack) ne
# sont pas écrits : ils servent à fabriquer le coup sauté.
ANIMS = [("idle", 0, 5), ("run", 2, 8), ("slash", 5, 6), ("hurt", 6, 10), ("_crouch", 3, 4), ("_air", 4, 4)]
# Les animations écrites : celles du pack, puis deux coups fabriqués ici (le coup retour, le coup sauté).
WRITTEN = ["idle", "run", "slash", "hurt", "slash2", "jump"]
# Le coup sauté monte au-dessus de la case du pack : ses images ont cette marge en haut, le sol est plus bas d'autant.
ROOM = 12
FLOOR = {"jump": CH + ROOM}

# Les calques : nom → fichier du pack. « f_helm_* » : le casque de l'homme, posé sur la tête de la femme.
LAYERS = {
    "m_skin": CAP + "Character skin colors/Male Skin1.png",
    "f_skin": CAP + "Character skin colors/Female Skin1.png",
    "m_hair": CAP + "Male Hair/Male Hair3.png",
    "f_hair": "GandalfHardcore 58x Hair/30x Female Hair/Female Hair12.png",
    "m_boots": CAP + "Male Clothing/Boots.png",
    "f_boots": CAP + "Female Clothing/Boots.png",
    "m_pants": CAP + "Male Clothing/Pants.png",
    "f_skirt": CAP + "Female Clothing/Skirt.png",
    # Ses cuissardes (jusqu'en haut des cuisses, on dirait un pantalon) : à la place de la jupe et des bottes courtes
    # quand elle montre ses bottes. Les brunes : le même cuir que les bottes courtes, plus un reflet.
    "f_thigh": "GandalfHardcore 43x Female Clothing/Brown Thigh-High Boots.png",
    "m_shirt": CAP + "Male Clothing/Shirt v2.png",
    "m_mail": "GandalfHardcore 7x Male Clothing/Chainmail.png",
    "f_corset": "GandalfHardcore 43x Female Clothing/Corset v2 Long Sleeves.png",
    "f_armor": "GandalfHardcore 43x Female Clothing/Armored Corset.png",
    "f_bodice": "GandalfHardcore 43x Female Clothing/Blue Bodice Long Sleeves.png",
    "m_gloves": "GandalfHardcore 14x Arm Layers/GandalfHardcore Arm Layers/Male/Gloves.png",
    "f_gloves": "GandalfHardcore 14x Arm Layers/GandalfHardcore Arm Layers/Female/Opera Gloves.png",
    "cape": "GandalfHardcore Back layers s/Cape red.png",
    "m_shield": "GandalfHardcore Back layers s/Male Circle Shield.png",
    "f_shield": "GandalfHardcore Back layers s/Female Circle Shield.png",
    "m_sword": HAND + "Male Hand/Iron Sword.png",
    "f_sword": HAND + "Female Hand/Iron Sword.png",
}
# Les coiffes (casques, chapeaux, masques du pack), une lettre chacune ; le jeu en donne une à chaque dessin de casque
# (HELM_OF, plus bas). Les couleurs ne comptent pas : le jeu reteint la coiffe d'après l'icône de la pièce.
FHATS = "GandalfHardcore 41x Hats/Female Hat/"
MASKS = "GandalfHardcore Masks/"
HEADGEAR = {
    # lettre : (calque de l'homme, calque de la femme) ; None : pris chez l'autre et décalé sur sa tête, image par image
    "g": (HATS + "Guard Helmet.png", None),              # casque de garde (chapel de fer)
    "v": (HATS + "Viking Helmet.png", None),             # casque à nasal
    "h": (HATS + "Viking Helmet with horns.png", None),  # casque à cornes
    "c": (HATS + "Chaperon.png", None),                  # chaperon (capuche)
    "k": (HATS + "Pumpkin hat.png", None),               # citrouille
    "n": (HATS + "Male Mining Helmet.png", FHATS + "Female Mining Helmet.png"),  # casque de mineur
    "f": (HATS + "Farming Hat M.png", FHATS + "Farming Hat F.png"),              # chapeau de paille
    "q": (HATS + "Male Blue cap.png", FHATS + "Female Blue cap.png"),            # casquette
    "e": (HATS + "Male Hat1.png", FHATS + "Female Hat1.png"),                    # bonnet à plume
    "r": (HATS + "Male Hat6.png", None),                 # grand chapeau à plume
    "w": (None, FHATS + "Witch hat.png"),                # chapeau de sorcière
    "d": (None, FHATS + "Headdress.png"),                # voile des pharaons (le « Headdress » du pack)
    "u": (None, FHATS + "Bunny ears1.png"),              # oreilles (de lapin, de chacal une fois teintes)
    "m": (MASKS + "Male Mask.png", MASKS + "Female Mask.png"),                   # masque
    "p": (MASKS + "Male Plague Mask.png", MASKS + "Female Plague Mask.png"),     # masque à bec
    "b": (MASKS + "Male Bandit Scarf.png", None),        # foulard de bandit
    "t": (None, MASKS + "Female Blue Face paint.png"),   # peinture de visage
}
# Les coiffes qui laissent voir les cheveux (chapeaux, masques) ; les autres les cachent (casques, capuche, citrouille).
KEEP_HAIR = "nfqerwdumpbt"
for letter, (male, female) in HEADGEAR.items():
    if male:
        LAYERS["m_helm_" + letter] = male
    if female:
        LAYERS["f_helm_" + letter] = female
# Ce qui manque à l'un est pris chez l'autre : (calque fabriqué, calque source).
SHIFTED = {("f_helm_" + k): ("m_helm_" + k) for k, (m, f) in HEADGEAR.items() if f is None}
SHIFTED.update({("m_helm_" + k): ("f_helm_" + k) for k, (m, f) in HEADGEAR.items() if m is None})

# La coiffe de chaque casque du jeu, d'après son nom (répartie à la main, au mieux). Un nom absent : la règle de kinds().
HELM_OF = {
    "Capuche du braconnier": "c", "Casque du bélier": "h", "Masque des haies": "t", "Crâne du chaman": "p",
    "Casque du forgeron": "q", "Masque du totem": "m", "Crâne du fossoyeur": "k", "Casque du bricoleur": "n",
    "Crinière du lion d'or": "r", "Casque du champion": "v", "Heaume de l'arène": "g", "Crinière du lion rouge": "r",
    "Couronne d'os": "d", "Masque du rebouteux": "p", "Casque du rôdeur": "e", "Bassinet du guet": "g",
    "Capuche de la sorcière": "w", "Heaume à épines": "h", "Casque du maraudeur": "b", "Casque du nain": "v",
    "Casque du corbeau": "p", "Heaume du vampire": "c", "Casque de l'écuyer": "g", "Casque du drakkar": "h",
    "Casque du croquemitaine": "k", "Casque du bouquetin": "h", "Heaume du preux": "g", "Casque du taureau": "h",
    "Casque de la sentinelle": "g", "Heaume du chevalier noir": "g", "Crâne de la crypte": "m", "Casque du shogun": "h",
    "Heaume de l'enclume": "g", "Casque du mineur": "n", "Heaume d'obsidienne": "v", "Casque du griffon": "r",
    "Casque de l'améthyste": "v", "Casque de l'aigle bleu": "e", "Heaume du templier": "g", "Casque du bouc noir": "h",
    "Casque de l'hoplite": "v", "Casque de cristal": "g", "Heaume du lion d'argent": "v", "Casque de l'épervier": "e",
    "Couronne de la catacombe": "d", "Casque des abysses": "v", "Heaume du croisé": "g", "Casque du myrmidon": "v",
    "Casque de César": "v", "Casque du mirage": "c", "Heaume de Seth": "u", "Casque du cobra": "c",
    "Capuche assassine": "c", "Casque du simoun": "b", "Casque de l'oasis": "f", "Heaume du roi des dunes": "d",
    "Heaume du paladin": "g", "Heaume de Ramsès": "d", "Heaume d'Horus": "p", "Casque d'Hannibal": "v",
    "Casque d'Alexandre": "r", "Heaume de l'archange": "r", "Casque de Thot": "p", "Heaume de Râ": "d",
    "Casque d'Achille": "r", "Heaume de Freyja": "v", "Heaume de Baldr": "g", "Heaume d'Heimdall": "h",
    "Casque de Roland": "g", "Heaume de Jeanne d'Arc": "g", "Casque d'Yggdrasil": "h", "Casque d'Amaterasu": "h",
    "Heaume de Charlemagne": "g", "Casque de Thor": "h", "Casque de la valkyrie": "v", "Casque de Susanoo": "h",
    "Heaume d'Odin": "r", "Heaume de Fafnir": "h", "Heaume de Nidhogg": "h", "Heaume de Jörmungand": "v",
    "Heaume du Néant": "m", "Heaume d'Héphaïstos": "g", "Capuche de la nébuleuse": "w", "Heaume de Typhon": "h",
    "Heaume du zéro absolu": "v", "Masque d'Anubis": "u", "Heaume de Vulcain": "g", "Heaume de Chronos": "m",
    "Heaume de Zeus": "r", "Casque de Léonidas": "r", "Heaume du trou noir": "m", "Heaume du roi dragon": "h",
    "Couronne de l'infini": "d", "Heaume de Tiamat": "h", "Heaume de Prométhée": "g", "Masque de l'éternité": "m",
}


def load(rel):
    return Image.open(os.path.join(PACK, rel)).convert("RGBA")


def cell(img, row, col):
    return img.crop((col * CW, row * CH, col * CW + CW, row * CH + CH))


def head(img, row, col):
    """Le haut de la tête : le milieu de ses quatre premières lignes, et sa première ligne."""
    c = cell(img, row, col)
    b = c.getbbox()
    if not b:
        return 40.0, 0
    xs = [x for x in range(CW) for y in range(b[1], b[1] + 4) if c.getpixel((x, y))[3] > 0]
    return (sum(xs) / len(xs) if xs else 40.0), b[1]


def frames_of(img, row, count):
    return [cell(img, row, k) for k in range(count)]


def shifted(layer, row, count, to_female=True):
    """Une coiffe de l'un posée sur la tête de l'autre : décalée, image par image, de l'écart entre leurs deux têtes."""
    skin_m, skin_f = load(LAYERS["m_skin"]), load(LAYERS["f_skin"])
    out = []
    for k in range(count):
        (mx, my), (fx, fy) = head(skin_m, row, k), head(skin_f, row, k)
        dx, dy = round(fx - mx), fy - my
        if not to_female:
            dx, dy = -dx, -dy
        src = cell(layer, row, k)
        f = Image.new("RGBA", (CW, CH), (0, 0, 0, 0))
        f.alpha_composite(src.crop((max(0, -dx), max(0, -dy), CW, CH)), (max(0, dx), max(0, dy)))
        out.append(f)
    return out


def crescent(size, cx, cy, radius, start, end, thick, faint=False):
    """Une traînée d'épée en croissant, dans le style de celle du pack : blanche, liseré mauve à l'intérieur, fine au
    départ du geste ([start], en degrés) et épaisse à son arrivée ([end]), là où est la lame. [faint] : la même,
    qui s'efface (des tirets sur la fin du geste), pour l'image d'après."""
    import math
    img = Image.new("RGBA", size, (0, 0, 0, 0))
    steps = 400
    for i in range(steps + 1):
        u = i / steps
        a = math.radians(start + (end - start) * u)
        if faint:
            if u < .55 or int(u * 18) % 3 == 2:
                continue
            w = 1.5
        else:
            w = 1 + (thick - 1) * min(1.0, u / .7) ** 1.5
        for k in range(int(w * 3) + 1):
            r = radius - k / 3
            x, y = round(cx + r * math.cos(a)), round(cy + r * math.sin(a))
            if 0 <= x < size[0] and 0 <= y < size[1]:
                inner = k >= int(w * 3) - 1 and w > 2
                img.putpixel((x, y), (174, 161, 188, 255) if inner else (255, 255, 255, 255))
    return img


def slash2(raw, name):
    """Le coup retour, inventé : depuis la garde, l'épée remonte devant lui jusqu'au-dessus de la tête (la pose
    « épée levée » du coup du pack), le corps avancé de deux pixels comme une fente, avec un croissant qui monte ;
    puis la traînée s'efface et il revient en garde. Toutes les couches reçoivent les mêmes images et le même
    décalage ; seule l'épée reçoit la traînée."""
    hit = raw[(name, "slash")]
    guard, raised = hit[0], hit[1]
    rest = raw[(name, "idle")][0]

    def forward(img, dx=-2):
        f = Image.new("RGBA", img.size, (0, 0, 0, 0))
        f.alpha_composite(img.crop((max(0, -dx), 0, img.width, img.height)), (max(0, dx), 0))
        return f

    frames = [guard, guard, forward(raised), forward(raised), forward(raised, -1), rest]
    if name.endswith("_sword"):
        # La lame levée de cette couche (homme ou femme) : le croissant finit à sa pointe.
        b = raised.getbbox()
        tip_x, tip_y = b[0] + (b[2] - b[0]) * .6, b[1] + 1
        cx, cy, radius = tip_x - 9, tip_y + 27, 28
        arc = crescent(raised.size, cx - 2, cy, radius, 135, 290, 9)
        thin = crescent(raised.size, cx - 2, cy, radius, 135, 290, 9, faint=True)
        for k, extra in ((2, arc), (3, thin)):
            f = frames[k].copy()
            f.alpha_composite(extra)
            f.alpha_composite(forward(raised))  # la lame reste devant sa traînée
            frames[k] = f
    return frames


def jump(raw, name):
    """Le coup sauté : il prend son élan (genoux pliés), s'élève l'épée levée, puis retombe en tranchant avec le
    grand croissant du coup du pack, qui s'efface. Les mêmes images et la même hauteur pour toutes les couches."""
    crouch, air, hit, rest = raw[(name, "_crouch")], raw[(name, "_air")], raw[(name, "slash")], raw[(name, "idle")][0]

    def put(img, lift):
        f = Image.new("RGBA", (CW, CH + ROOM), (0, 0, 0, 0))
        f.alpha_composite(img, (0, ROOM - lift))
        return f

    return [put(rest, 0), put(crouch[1], 0), put(air[0], 6), put(air[2], 10), put(hit[4], 0), put(hit[5], 0)]


# Le seuil sous lequel un pixel reste tel quel quand le jeu recolore le calque : les traits du pack (#13131c, #0c1019,
# #140b0f, #1c1a1a : 0,08 à 0,11). Au-dessus, tout prend la couleur de la pièce, ombres comprises : à 0,2, l'ombre du
# cuir des bottes (#261e19), les plis du pantalon (#330f1f), les rainures du bouclier, l'ombre des sangles de l'armure
# ou du chapeau de sorcière restaient de leur couleur d'origine, quelle que soit celle de la pièce.
TINT_FLOOR = .12
# Sauf : le masque de l'homme, un chapeau noir (tons de 0,04 à 0,14) : à 0,12, quelques pixels passaient en couleur.
TINT_FLOORS = {"m_helm_m": .2}


def mean_value(frames, floor=TINT_FLOOR):
    vals = []
    for f in frames:
        for c in f.getdata():
            if c[3] >= 128:
                v = max(c[:3]) / 255
                if v > floor:
                    vals.append(v)
    return sum(vals) / len(vals) if vals else .6


def kinds():
    """Le calque de chaque dessin de casque et d'armure, d'après le premier mot de son nom français."""
    fr = open(os.path.join(REPO, "app/src/main/res/values-fr/strings_rpg_items.xml"), encoding="utf-8").read()

    def names(slot):
        block = re.search(r'rpg_item_names_%d">(.*?)</string-array>' % slot, fr, re.S).group(1)
        return [x.replace("\\'", "'") for x in re.findall(r"<item>(.*?)</item>", block)]

    def helm(n):
        if n in HELM_OF:
            return HELM_OF[n]
        first = n.split(" ")[0].lower()
        if re.search(r"(?i)bélier|taureau|corn", n):
            return "h"
        if first in ("heaume", "bassinet"):
            return "g"
        if first == "capuche":
            return "c"
        if first in ("masque", "crâne"):
            return "m"
        return "v"

    def armor(n):
        first = n.split(" ")[0].lower()
        if first == "robe":
            return "r"
        if first in ("tunique", "veste", "gilet", "manteau", "chemise", "gambison", "corselet"):
            return "l"
        return "a"

    return "".join(helm(n) for n in names(1)), "".join(armor(n) for n in names(2))


def main():
    images = {name: load(rel) for name, rel in LAYERS.items()}
    # Toutes les images de tous les calques, animation par animation.
    raw = {}
    for name, img in images.items():
        for anim, row, count in ANIMS:
            raw[(name, anim)] = frames_of(img, row, count)
    for name, src in SHIFTED.items():
        for anim, row, count in ANIMS:
            raw[(name, anim)] = shifted(images[src], row, count, to_female=name.startswith("f_"))
    for name in sorted({n for n, _ in raw}):
        raw[(name, "slash2")] = slash2(raw, name)
        raw[(name, "jump")] = jump(raw, name)
    # La place des pieds : le milieu du bas de la peau de l'homme, au repos.
    idle = cell(images["m_skin"], 0, 0)
    feet = [x for x in range(CW) for y in range(CH - 3, CH) if idle.getpixel((x, y))[3] > 0]
    foot_x = round(sum(feet) / len(feet))
    rest = idle.getbbox()
    # Une case par animation : tout ce que les calques occupent.
    boxes = {}
    for anim in WRITTEN:
        box = None
        for (name, a), frames in raw.items():
            if a != anim:
                continue
            for f in frames:
                b = f.getbbox()
                if b:
                    box = b if box is None else (min(box[0], b[0]), min(box[1], b[1]), max(box[2], b[2]), max(box[3], b[3]))
        boxes[anim] = box
    parts, drawings, means = [], [], {}
    layer_names = sorted({n for n, _ in raw})
    
    for name in layer_names:
        means[name] = mean_value([f for (n, a), fs in raw.items() if n == name and a in WRITTEN for f in fs], TINT_FLOORS.get(name, TINT_FLOOR))
        for anim in WRITTEN:
            x0, y0, x1, y1 = boxes[anim]
            frames = [f.crop((x0, y0, x1, y1)) for f in raw[(name, anim)]]
            text = pxpack.encode("gh_%s_%s" % (name, anim), frames, foot_x - x0, FLOOR.get(anim, CH) - y0)
            # La taille au repos : celle de l'homme qui attend, pour les barres et le portrait.
            head_line, rest_text = text.split("\n", 1)
            h = head_line.split()
            h[6], h[7] = str(rest[2] - rest[0]), str(rest[3] - rest[1])
            parts.append(" ".join(h) + "\n" + rest_text)
            drawings.append(("gh_%s_%s" % (name, anim), frames))
    kb = pxpack.write("personnages/gandalf_heros", [
        "Les deux héros de l'Aventure en pièces de personnage (pack GandalfHardcore, usage en jeu libre, pas de revente du pack).",
        "Écrit par tools/pixel/convertir_gandalf_heros.py. gh_<calque>_<animation> ; animations : idle, run, slash, hurt,",
        "slash2 (coup retour) et jump (coup sauté), fabriquées par l'outil à partir des poses du pack.",
        "Le pack regarde à gauche : le jeu retourne les héros. Toutes les animations d'un nom ont la même case."], parts)
    helms, armors = kinds()
    kt = os.path.join(REPO, "app/src/main/java/com/Atom2Universe/app/crypto/rpg/ui/RpgPieceTables.kt")
    with open(kt, "w", encoding="utf-8", newline="\n") as f:
        f.write("package com.Atom2Universe.app.crypto.rpg.ui\n\n")
        f.write("/** Écrit par tools/pixel/convertir_gandalf_heros.py : ne pas modifier à la main. */\n")
        f.write("internal object RpgPieceTables {\n")
        f.write("    /**\n     * La coiffe de chaque dessin de casque (rang de [RpgArt.designIndex]), répartie à la main d'après son nom :\n")
        f.write("     * g garde, v nasal, h cornes, c chaperon, k citrouille, n mineur, f paille, q casquette, e bonnet à plume,\n")
        f.write("     * r grand chapeau à plume, w sorcière, d voile de pharaon, u oreilles, m masque, p masque à bec, b foulard, t peinture.\n     */\n")
        f.write('    const val HELMS = "%s"\n\n' % helms)
        f.write("    /** Les coiffes qui laissent voir les cheveux (chapeaux, masques) ; les autres les cachent. */\n")
        f.write('    const val KEEP_HAIR = "%s"\n\n' % KEEP_HAIR)
        f.write("    /** L'armure de chaque dessin d'armure : a armure (mailles, corset armuré), l légère (chemise, corset), r robe. */\n")
        f.write('    const val ARMORS = "%s"\n\n' % armors)
        f.write("    /** La valeur moyenne (de 0 à 1) de chaque calque : recoloré, il garde ses ombres et ses lumières. */\n")
        f.write("    val MEANS = mapOf(\n")
        f.write(",\n".join('        "%s" to %.3ff' % (n, means[n]) for n in layer_names))
        f.write(",\n    )\n\n")
        f.write("    /** Le seuil de valeur sous lequel un pixel reste tel quel quand le jeu recolore un calque : les traits noirs. */\n")
        f.write("    const val FLOOR = %.3ff\n\n" % TINT_FLOOR)
        f.write("    /** Les calques qui ont un autre seuil que [FLOOR]. */\n")
        f.write("    val FLOORS = mapOf(\n")
        f.write(",\n".join('        "%s" to %.3ff' % (n, TINT_FLOORS[n]) for n in sorted(TINT_FLOORS)))
        f.write(",\n    )\n}\n")
    print("personnages/gandalf_heros.txt : %d dessins, %d Ko ; casques %d, armures %d" % (len(parts), kb, len(helms), len(armors)))
    if CONTROLE:
        pxpack.sheet("Héros en pièces (GandalfHardcore)", drawings, os.path.join(CONTROLE, "gandalf_heros"), shown=10)


main()
