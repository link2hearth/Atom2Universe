"""Shaia (pack « Ruin Runners » de picopico256) pour l'Aventure : ses animations, sa carte de zones, des planches de contrôle.

    python -I tools/rpg/convertir_shaia.py "<dossier shaia_>" [dossier des planches de contrôle] [--pilote]

Second habit de l'héroïne. Les dessins restent tels quels (256 × 256 dans le pack, recadrés) : le jeu les pose sur une
couche trois fois plus fine que la bande, jamais réduits.
Écrit dans app/src/main/assets/pixel, au format de games/pixel/PxPack.kt :
  personnages/shaia.txt        les animations (ANIMATIONS), dans les couleurs du pack ;
  personnages/shaia_zones.txt  pour chaque animation un dessin `<animation>_zones` où chaque lettre marque une zone :
        a  cheveux    (couleur du casque porté)
        b  maillot    (le haut, le bas, leurs cordons, l'épaulière : couleur de l'armure)
        c  brassard   (le brassard du bras de l'épée, le gantelet du bras du bouclier : couleur des gants)
        d  lanières   (les lanières qui montent aux genoux, leurs rivets, les semelles : couleur des bottes)
        e  bouclier   (le bois, le cerclage, la bosse : couleur du bouclier)
        f  épée       (lame, garde, poignée et traînée du coup : couleur de l'arme)
        g  effet      (le tourbillon vert du coup circulaire : couleur de l'arme, en gardant son éclat)
  La peau, les yeux et les traits noirs n'ont pas de zone : ils ne changent jamais.

Les zones sont trouvées par les couleurs et la forme (les mêmes bruns servent aux lanières, au bouclier et au brassard ;
le même acier à la lame, aux cordons et aux rivets) ; CORRECTIONS force une zone là où la règle se trompe.
"""
import colorsys
import os
import sys
from PIL import Image, ImageDraw

ICI = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(os.path.dirname(os.path.dirname(ICI)), "app", "src", "main", "assets", "pixel")
ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&()*+,-/:<=>?[]^_{|}"

CHEVEUX, MAILLOT, BRASSARD, LANIERE, BOUCLIER, EPEE, EFFET = "abcdefg"
ZONES = (CHEVEUX, MAILLOT, BRASSARD, LANIERE, BOUCLIER, EPEE, EFFET)

PEAU = {"f9ceb6", "f9ccb5", "f2ae97", "f2ad96", "bd7e69", "ffeed5", "ffedd5"}
TRAIT_PEAU = {"7b4a45", "7a4a46", "794a47", "784a48"}
BRUN = {"4e2e2b", "4d2d2b"}
NOIR = {"040607", "040506", "000000", "12181e", "12191f"}
OR = {"f8e870", "e9c851", "daa730", "ae8526", "ad8227", "82611a", "82621a", "fff9cf", "58420c"}
ROUGE = {"b0170e", "920e08", "780800", "650701", "530702", "e4574f", "f58a84", "ad0900"}
ACIER = {"f4f4fb", "f3f3fb", "d3d9e3", "d3d8e3", "a6b0c0", "a7b1c0", "7b889d", "7b899d", "ecebdf", "ffffff"}
CERCLE = {"4e6079", "4e5f78", "313f4f", "303f50", "425064", "415165", "212d39", "212e3a", "4f5f77"}
BLEU = {"1668a4", "0f5685", "0e88db", "133955", "a9dcff", "60bdfd", "052732", "222557"}
# Les effets peints dans le pack : le tourbillon vert du coup circulaire.
EFFETS = {"bdfe3c", "fbffd2", "f5ff7d", "6fec1e"}

PACK = os.path.join("ruin_runners_shaia", "sprites", "shaia")
SPECIAL = os.path.join("shaia_ver04_01", "shaia", "special")


def suite(dossier, prefixe, n, debut=1, chiffres=2):
    return [os.path.join(dossier, f"{prefixe}{k:0{chiffres}d}.png") for k in range(debut, debut + n)]


C, A, D = os.path.join(PACK, "sprites_common"), os.path.join(PACK, "sprites_attack"), os.path.join(PACK, "sprites_damage")
# nom -> fichiers, dans l'ordre. Le point des pieds vient de la première image de « shaia_idle ».
# Un coup commence par sa première image en double : la bande saute l'image 0 d'un coup (la garde des autres habits).
def coup(fichiers):
    return fichiers[:1] + fichiers


# Les animations posées plus en avant que leurs pieds, en points du dessin : la fente basse (épée tendue, genou presque
# à terre) recule tout le corps dans le pack ; sans ce décalage, son épée frappait là où Shaia se tient (01/12/2026).
AVANCE = {"shaia_sp_low": 40}

AP = os.path.join(PACK, "sprites_append")
ANIMATIONS = [
    ("shaia_idle", suite(C, "common_00_idle_stand_A", 8)),
    ("shaia_run", suite(C, "common_12_run", 6)),
    # Les quatre coups classiques, qui tournent (un sur cinq chacun) ; puis les coups spéciaux (le dernier cinquième).
    ("shaia_slash", coup(suite(A, "attack_01_cobination01", 6))),
    ("shaia_slash2", coup(suite(A, "attack_02_cobination02", 6))),
    ("shaia_slash3", coup(suite(A, "attack_03_cobination03", 7))),
    ("shaia_slash4", coup(suite(A, "attack_04_cobination04", 11))),
    ("shaia_sp_knee", coup(suite(A, "attack_05_knee", 6))),
    ("shaia_sp_kick", coup(suite(A, "attack_06_run_kick_begin", 2) + suite(A, "attack_06_run_kick_", 2) + suite(A, "attack_06_run_kick_end", 5))),
    ("shaia_sp_low", coup(suite(A, "attack_11_crounch_attack01", 6))),
    ("shaia_sp_low2", coup(suite(A, "attack_11_crounch_attack02", 9))),
    ("shaia_sp_jump", coup(suite(A, "attack_21_jump_attack", 7))),
    ("shaia_sp_circle", coup(suite(SPECIAL, "special_03_circle_slash_", 18))),
    ("shaia_sp_dash", coup(suite(SPECIAL, "special_01_shield_dash_begin_", 2) + suite(SPECIAL, "special_01_shield_dash_loop_", 3)
                          + suite(SPECIAL, "special_01_shield_dash_end_", 5))),
    ("shaia_sp_rising", coup(suite(SPECIAL, "special_02_rising_begin_", 3) + suite(SPECIAL, "special_02_rising_attack_", 3)
                            + suite(SPECIAL, "special_02_rising_end_", 3))),
    ("shaia_guard", suite(C, "common_31_guard_stand", 2)),
    ("shaia_hurt", [os.path.join(D, "damage_02_damage_body.png"), os.path.join(D, "damage_01_damage_head.png"),
                    os.path.join(D, "damage_11_blow_lying_A01.png")]),
    ("shaia_fall", suite(D, "damage_11_blow_begin", 3) + [os.path.join(D, "damage_11_blow_air01.png")]
                   + suite(D, "damage_11_blow_landing_A", 4)),
    ("shaia_rise", suite(D, "damage_13_standup", 4)),
    # Le charme, dans la fiche du héros, de temps en temps : elle tient la pose un moment.
    ("shaia_charm", suite(SPECIAL, "special_10_charm_magic_begin_", 5) + suite(SPECIAL, "special_10_charm_magic_loop_", 1) * 4
                    + suite(SPECIAL, "special_10_charm_magic_end_", 5)),
]
PILOTE = ("shaia_idle", "shaia_run", "shaia_slash", "shaia_hurt")

# Par animation et par image : (zone ou ".", x0, y0, x1, y1) dans la toile du pack (256 × 256), bords compris, puis
# éventuellement les zones concernées (toutes sinon) et les couleurs concernées. Appliquées après la règle, dans l'ordre.
CORRECTIONS = {
    # Le coup de genou : le tibia levé passe devant le bouclier, tout près de la main de l'épée. Ses lanières ne sont
    # pas le brassard (qui reste sur l'avant-bras, plus haut).
    "shaia_sp_knee": {k: [(LANIERE, 128, 168, 172, 220, (BRASSARD,))] for k in (2, 5)},
    # L'attaque accroupie, la lame tenue à plat au-dessus de la tête : le haut des cheveux, sous la lame, n'est pas la garde.
    "shaia_sp_low": {k: [(CHEVEUX, 60, 168, 112, 181, (EPEE,), OR)] for k in (0, 1)},
    # Le second coup accroupi lève le bouclier à plat au-dessus de la tête (vu par-dessous, plein de reflets) : ses
    # bruns ne sont pas des lanières.
    "shaia_sp_low2": {2: [(BOUCLIER, 123, 191, 166, 221, (LANIERE,))], 3: [(BOUCLIER, 173, 181, 219, 215, (LANIERE, EPEE))],
                      4: [(BOUCLIER, 139, 161, 221, 191, (LANIERE,))], 5: [(BOUCLIER, 142, 163, 188, 184, (LANIERE,))],
                      6: [(BOUCLIER, 142, 163, 188, 185, (LANIERE,))]},
    # Le coup circulaire : à l'image où la lame brille toute en jaune pâle, devant elle, c'est l'épée.
    "shaia_sp_circle": {4: [(EPEE, 168, 158, 255, 182, (CHEVEUX,))]},
}


def hexa(p):
    return "%02x%02x%02x" % p[:3]


def charger(racine, chemin):
    im = Image.open(os.path.join(racine, chemin)).convert("RGBA")
    w, h = im.size
    px = im.load()
    return [[hexa(px[x, y]) if px[x, y][3] >= 128 else None for x in range(w)] for y in range(h)]


V4 = ((1, 0), (-1, 0), (0, 1), (0, -1))
V8 = V4 + ((1, 1), (1, -1), (-1, 1), (-1, -1))


def taches(g, dedans, voisins=V8):
    """Les morceaux d'un seul tenant des pixels où dedans(x, y) est vrai."""
    h, w = len(g), len(g[0])
    vu = set()
    out = []
    for y in range(h):
        for x in range(w):
            if (x, y) in vu or not dedans(x, y):
                continue
            pile = [(x, y)]
            vu.add((x, y))
            t = []
            while pile:
                cx, cy = pile.pop()
                t.append((cx, cy))
                for dx, dy in voisins:
                    nx, ny = cx + dx, cy + dy
                    if 0 <= nx < w and 0 <= ny < h and (nx, ny) not in vu and dedans(nx, ny):
                        vu.add((nx, ny))
                        pile.append((nx, ny))
            out.append(t)
    return out


def touche(tache, ensemble, rayon=1):
    for x, y in tache:
        for dy in range(-rayon, rayon + 1):
            for dx in range(-rayon, rayon + 1):
                if (x + dx, y + dy) in ensemble:
                    return True
    return False


def zones_de(nom, k, g):
    h, w = len(g), len(g[0])
    z = [[None] * w for _ in range(h)]

    def de(couleurs):
        return lambda x, y: g[y][x] in couleurs

    def poser(tache, lettre):
        for x, y in tache:
            z[y][x] = lettre

    def lettres(lettre):
        return {(x, y) for y in range(h) for x in range(w) if z[y][x] == lettre}

    peau = {(x, y) for y in range(h) for x in range(w) if g[y][x] in PEAU}
    rouge = {(x, y) for y in range(h) for x in range(w) if g[y][x] in ROUGE}
    vide = {(x, y) for y in range(-1, h + 1) for x in range(-1, w + 1) if not (0 <= x < w and 0 <= y < h) or g[y][x] is None}
    cuir = BRUN | TRAIT_PEAU

    def carre(t, n):
        """Vrai si la tache contient un carré plein de n × n pixels de cuir, presque tous du brun foncé : le bois du
        bouclier, pas une lanière (une jambe dans l'ombre mêle ses lanières aux tons moyens de la peau)."""
        for x, y in t:
            fonces = 0
            for dy in range(n):
                for dx in range(n):
                    c = g[y + dy][x + dx] if 0 <= x + dx < w and 0 <= y + dy < h else None
                    if c not in cuir:
                        break
                    fonces += c in BRUN
                else:
                    continue
                break
            else:
                if fonces * 10 >= n * n * 8:
                    return True
        return False

    def plein(t, n):
        """Vrai si la tache contient un carré plein de n × n de ses pixels : un cordon, lui, est un trait."""
        dans = set(t)
        return any(all((x + dx, y + dy) in dans for dy in range(n) for dx in range(n)) for x, y in t)

    def compact(t):
        """Un morceau ramassé (moins de 20 pixels de côté, sa boîte presque pleine) : pas une lame ni une traînée."""
        xs = [p[0] for p in t]; ys = [p[1] for p in t]
        bw, bh = max(xs) - min(xs) + 1, max(ys) - min(ys) + 1
        return max(bw, bh) < 20 and len(t) * 100 >= bw * bh * 45

    # Le bois du bouclier : un brun assez épais pour y loger un carré de 7 pixels (une lanière, un brassard n'en ont pas),
    # ou de 5 contre un grand gris bleu qui touche le vide (son cerclage, quand il est vu de biais).
    bruns = taches(g, de(BRUN), V4)
    bords = set()
    for t in taches(g, de(CERCLE)):
        if len(t) >= 15 and touche(t, vide):
            bords.update(t)
    bois = set()
    restes = []
    for t in bruns:
        if carre(t, 7) or carre(t, 5) and touche(t, bords, 2):
            # Seul le disque épais est du bois : ce qui en dépasse en bandes minces (les lanières d'une jambe posée
            # devant le bouclier) n'y reste pas. Ouverture : le cœur à 2 pixels de tout bord, regonflé de 2 pixels.
            dans = set(t)
            def plein5(x, y):
                fonces = 0
                for dy in range(-2, 3):
                    for dx in range(-2, 3):
                        c = g[y + dy][x + dx] if 0 <= x + dx < w and 0 <= y + dy < h else None
                        if c not in cuir:
                            return False
                        fonces += c in BRUN
                return fonces >= 17
            coeur = {(x, y) for x, y in t if plein5(x, y)}
            if not coeur:
                # Vu de l'intérieur ou plein de reflets, aucun cœur net : tout le morceau reste du bois.
                coeur = set(t)
            disque = set(coeur)
            for _ in range(3):
                disque |= {(x + dx, y + dy) for x, y in disque for dx, dy in V8 if (x + dx, y + dy) in dans}
            poser(disque, BOUCLIER)
            bois.update(disque)
            reste = dans - disque
            if reste:
                restes += taches(g, lambda x, y: (x, y) in reste)
    # Un morceau dont le disque a été pris n'est plus représenté que par ses restes.
    bruns = [t for t in bruns if not any(p in bois for p in t)]
    ids_restes = {id(t) for t in restes}
    bruns += restes
    # Le gris bleu : le cerclage (contre le bois et le vide), les cordons du maillot (petits, contre le rouge), le
    # gantelet (petit contre la peau, ou posé sur le bois sans toucher le vide), sinon le cerclage encore.
    # Les miettes de ce gris (les rivets d'une lanière dans l'ombre) attendent : elles prendront la zone qu'elles touchent.
    miettes = []
    def dans_le_cuir(t):
        """Vrai si ce qui entoure la tache est surtout du brun foncé hors bouclier : des rivets sur une lanière."""
        dans = set(t)
        autour = {(x + dx, y + dy) for x, y in t for dx, dy in V8} - dans
        autour = [p for p in autour if 0 <= p[0] < w and 0 <= p[1] < h and g[p[1]][p[0]] is not None]
        return bool(autour) and sum(1 for x, y in autour if g[y][x] in BRUN and (x, y) not in bois) * 2 >= len(autour)

    for t in taches(g, de(CERCLE)):
        if len(t) < 8 or len(t) < 40 and dans_le_cuir(t):
            miettes.append(t)
        elif touche(t, bois) and touche(t, vide) and len(t) >= 15:
            poser(t, BOUCLIER)
        elif len(t) < 40 and touche(t, rouge) and not plein(t, 3):
            poser(t, MAILLOT)
        elif touche(t, peau) and len(t) < 40 or not touche(t, vide) and len(t) < 150:
            poser(t, BRASSARD)
        else:
            poser(t, BOUCLIER)
    cercle = lettres(BOUCLIER) - bois
    # Le bouclier vu de profil : un bois plus mince, collé au cerclage (pas ce qui vient d'être retiré du disque).
    for t in bruns:
        if id(t) not in ids_restes and not z[t[0][1]][t[0][0]] and touche(t, cercle, 2) and carre(t, 4):
            poser(t, BOUCLIER)
    cercle = lettres(BOUCLIER)
    # La lame et la traînée : les grands morceaux d'acier ; collés au cerclage, ce sont ses reflets.
    petits_aciers = list(miettes)
    for t in taches(g, de(ACIER)):
        if len(t) < 25:
            petits_aciers.append(t)
        elif sum(1 for p in t if touche([p], cercle)) * 10 >= len(t) * 3:
            poser(t, BOUCLIER)
        elif compact(t) and touche(t, peau):
            # L'épaulière du bras du bouclier : un acier ramassé sur la peau, pas une lame. C'est de l'armure.
            poser(t, MAILLOT)
        else:
            poser(t, EPEE)
    epee = lettres(EPEE)
    # La garde, dorée comme les cheveux : un petit morceau d'or contre la lame, ou contre la poignée bleue quand la
    # lame est cachée. La poignée : du bleu près d'elles (la main la coupe souvent de la garde).
    ors = taches(g, de(OR))
    grandes_meches = set()
    for t in ors:
        if len(t) >= 60:
            grandes_meches.update(t)
    bleu = {(x, y) for y in range(h) for x in range(w) if g[y][x] in BLEU}
    for t in ors:
        # Une lame qui brille en jaune (coup circulaire, enchantement) : un or mince, sans l'épaisseur d'une mèche.
        pale = sum(1 for x, y in t if g[y][x] == "fff9cf")
        # Une garde : petite, pas une mèche détachée de la chevelure (elle en reste tout près).
        garde_ = len(t) < 100 and not touche(t, grandes_meches, 2) or len(t) < 120 and touche(t, epee) and (touche(t, bleu, 3) or not plein(t, 4))
        if touche(t, epee, 2) and (garde_ or pale * 10 >= len(t) * 6) or len(t) < 25 and touche(t, bleu, 2) and not touche(t, grandes_meches, 2):
            poser(t, EPEE)
        else:
            poser(t, CHEVEUX)
    epee = lettres(EPEE)
    for t in taches(g, de(BLEU)):
        if touche(t, epee, 6):
            poser(t, EPEE)
    epee = lettres(EPEE)
    # La lame qui brille, quand aucun acier ne se voit : elle touche la garde, trouvée juste avant.
    for t in ors:
        pale = sum(1 for x, y in t if g[y][x] == "fff9cf")
        if z[t[0][1]][t[0][0]] == CHEVEUX and pale * 10 >= len(t) * 6 and touche(t, epee, 2):
            poser(t, EPEE)
    epee = lettres(EPEE)
    cheveux = lettres(CHEVEUX)
    oeil = {(x, y) for y in range(h) for x in range(w) if g[y][x] in BLEU and z[y][x] is None}
    manche = {(x, y) for (x, y) in epee if g[y][x] in OR or g[y][x] in BLEU}
    # Les autres bruns. Les traits du visage (petits, contre les cheveux ou l'œil) n'en sont pas ; un petit brun
    # contre le rouge est une bretelle du maillot dans l'ombre. Le cuir est épais : un contour de la peau, d'un
    # pixel, n'est gardé que collé au cuir (le bord d'une lanière), sinon il reste un trait.

    def epais(x, y):
        return sum(1 for dy in (-1, 0, 1) for dx in (-1, 0, 1)
                   if 0 <= x + dx < w and 0 <= y + dy < h and g[y + dy][x + dx] in cuir) >= 6
    coeur = {(x, y) for y in range(h) for x in range(w) if g[y][x] in BRUN and epais(x, y)}
    garde = set(coeur)
    bord = set(coeur)
    for _ in range(2):
        bord = {(x + dx, y + dy) for (x, y) in bord for dx, dy in V8
                if 0 <= x + dx < w and 0 <= y + dy < h and g[y + dy][x + dx] in BRUN and (x + dx, y + dy) not in garde}
        garde |= bord
    groupe = {}
    for t8 in taches(g, lambda x, y: g[y][x] in BRUN and (x, y) not in bois):
        for p in t8:
            groupe[p] = t8
    # Le brassard (près de la poignée), les lanières.
    for t in bruns:
        if z[t[0][1]][t[0][0]]:
            continue
        if len(t) < 30 and (touche(t, cheveux) or touche(t, oeil, 3)):
            continue
        if len(t) < 30 and touche(t, rouge):
            poser(t, MAILLOT)
            continue
        # Les parties sombres du gantelet posé sur le bouclier, et les plis du poing qui le tient.
        if (id(t) in ids_restes or len(t) < 40) and touche(t, lettres(BRASSARD), 2):
            poser(t, BRASSARD)
            continue
        t = [p for p in t if p in garde]
        if not t:
            continue
        # La distance à la poignée se compte sur tout le brun d'un seul tenant (même par les coins) : un brassard
        # coupé en deux par un pli reste un brassard.
        tout = groupe.get(t[0], t)
        if manche and min(abs(x - mx) + abs(y - my) for x, y in tout for mx, my in manche) <= 12:
            poser(t, BRASSARD)
        else:
            poser(t, LANIERE)
    # Le bois du bouclier a des reflets aux couleurs de la peau : ce qui est presque entouré de bouclier en est.
    for _ in range(6):
        a_faire = []
        for y in range(h):
            for x in range(w):
                if g[y][x] is None or z[y][x] or g[y][x] in OR:
                    continue
                if sum(1 for dx, dy in V4 if 0 <= x + dx < w and 0 <= y + dy < h and z[y + dy][x + dx] == BOUCLIER) >= 3:
                    a_faire.append((x, y))
        if not a_faire:
            break
        for x, y in a_faire:
            z[y][x] = BOUCLIER
    # Le brun moyen sert aux ombres de la peau (des traits d'un pixel) et au cuir : le brassard en est presque tout
    # entier, la bride de la cheville aussi. Un morceau épais (un carré de 3) collé au cuir en est, ou près de la poignée.
    for t in taches(g, lambda x, y: g[y][x] in TRAIT_PEAU and z[y][x] is None):
        if not plein(t, 3):
            continue
        for lettre in (BRASSARD, LANIERE, BOUCLIER):
            if touche(t, lettres(lettre), 1 if lettre == BOUCLIER else 3):
                poser(t, lettre)
                break
        else:
            if manche and min(abs(x - mx) + abs(y - my) for x, y in t for mx, my in manche) <= 8:
                poser(t, BRASSARD)
    # Les bruns foncés restés seuls (un pixel au bord d'une lanière ou d'un brassard) rejoignent le cuir qu'ils touchent.
    for y in range(h):
        for x in range(w):
            if g[y][x] in BRUN and z[y][x] is None:
                autour = [z[y + dy][x + dx] for dx, dy in V8 if 0 <= x + dx < w and 0 <= y + dy < h]
                for lettre in (LANIERE, BRASSARD):
                    if lettre in autour:
                        z[y][x] = lettre
                        break
    # Les tons moyens du cuir (les mêmes que les traits de la peau) : seulement entourés de cuir.
    for _ in range(2):
        a_faire = []
        for y in range(h):
            for x in range(w):
                if g[y][x] not in TRAIT_PEAU or z[y][x]:
                    continue
                autour = [z[y + dy][x + dx] for dx, dy in V4 if 0 <= x + dx < w and 0 <= y + dy < h]
                for lettre in (BOUCLIER, LANIERE, BRASSARD):
                    if autour.count(lettre) >= 2:
                        a_faire.append((x, y, lettre))
                        break
        for x, y, lettre in a_faire:
            z[y][x] = lettre
    # Le maillot ; puis les petits aciers : cordons contre le rouge, rivets dans le cuir, sinon (blanc des yeux) rien.
    for y in range(h):
        for x in range(w):
            if g[y][x] in ROUGE:
                z[y][x] = MAILLOT
    for t in petits_aciers:
        for lettre in (MAILLOT, LANIERE, BOUCLIER, BRASSARD, EPEE):
            if touche(t, lettres(lettre)):
                poser(t, lettre)
                break
    for y in range(h):
        for x in range(w):
            if g[y][x] in EFFETS:
                z[y][x] = EFFET
    # Les corrections à la main.
    for (lettre, x0, y0, x1, y1, *quoi) in CORRECTIONS.get(nom, {}).get(k, []):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                if g[y][x] is not None and (not quoi or z[y][x] in quoi[0]) and (len(quoi) < 2 or g[y][x] in quoi[1]):
                    z[y][x] = None if lettre == "." else lettre
    return z


def boite(grilles):
    xs, ys = [], []
    for g in grilles:
        for y, ligne in enumerate(g):
            for x, c in enumerate(ligne):
                if c is not None:
                    xs.append(x)
                    ys.append(y)
    return min(xs), min(ys), max(xs) + 1, max(ys) + 1


def preparer(racine, noms=None):
    """nom -> (images, zones, boîte, en-tête)."""
    out = {}
    pied = None
    for nom, fichiers in ANIMATIONS:
        if noms and nom not in noms and nom != "shaia_idle":
            continue
        grilles = [charger(racine, f) for f in fichiers]
        zones = [zones_de(nom, k, g) for k, g in enumerate(grilles)]
        if pied is None:
            # Les pieds : sous le corps de la première image de repos, au milieu de son maillot ; le corps sans l'épée.
            g, z = grilles[0], zones[0]
            rouges = [x for y in range(len(g)) for x in range(len(g[0])) if z[y][x] == MAILLOT]
            corps = [(x, y) for y in range(len(g)) for x in range(len(g[0])) if g[y][x] is not None and z[y][x] != EPEE]
            x0 = min(p[0] for p in corps); x1 = max(p[0] for p in corps) + 1
            y0 = min(p[1] for p in corps); y1 = max(p[1] for p in corps) + 1
            pied = (sum(rouges) // len(rouges), y1, x1 - x0, y1 - y0)
        b = boite(grilles)
        tete = [len(grilles), b[2] - b[0], b[3] - b[1], pied[0] - b[0] - AVANCE.get(nom, 0), pied[1] - b[1], pied[2], pied[3], 0]
        out[nom] = (grilles, zones, b, tete)
        print(nom, tete)
    return out


def rangee(lettres):
    out = []
    i = 0
    while i < len(lettres):
        j = i
        while j < len(lettres) and lettres[j] == lettres[i]:
            j += 1
        out.append((str(j - i) if j - i > 1 else "") + lettres[i])
        i = j
    return "".join(out)


def ecrire(dessins, sortie):
    lignes = ["; Shaia, du pack « Ruin Runners » de picopico256 (usage en jeu libre, pas de redistribution du pack) : second habit de l'héroïne.",
              "; Dessins intacts, posés sur une couche trois fois plus fine que la bande. Fabriqué par tools/rpg/convertir_shaia.py.", ""]
    cartes = ["; Les zones de Shaia, image par image : a cheveux, b maillot, c brassard et gantelet, d lanières, e bouclier, f épée.",
              "; Fabriqué par tools/rpg/convertir_shaia.py : corriger CORRECTIONS et le relancer.", ""]
    for nom, (grilles, zones, b, tete) in dessins.items():
        palette = []
        for g in grilles:
            for y in range(b[1], b[3]):
                for x in range(b[0], b[2]):
                    if g[y][x] is not None and g[y][x] not in palette:
                        palette.append(g[y][x])
        assert len(palette) <= len(ALPHABET), nom
        lignes.append("@" + nom + " " + " ".join(str(v) for v in tete))
        lignes.append("~" + " ".join(palette))
        cartes.append("@" + nom + "_zones " + " ".join(str(v) for v in tete))
        cartes.append("~" + " ".join("%06x" % (i + 1) for i in range(len(ZONES))))
        for g, z in zip(grilles, zones):
            for y in range(b[1], b[3]):
                lignes.append(rangee(["." if g[y][x] is None else ALPHABET[palette.index(g[y][x])] for x in range(b[0], b[2])]))
                cartes.append(rangee([z[y][x] or "." for x in range(b[0], b[2])]))
        lignes.append("")
        cartes.append("")
    for fichier, texte in (("personnages/shaia.txt", lignes), ("personnages/shaia_zones.txt", cartes)):
        with open(os.path.join(sortie, fichier), "w", encoding="utf-8", newline="\n") as f:
            f.write("\n".join(texte))


TEINTES = {CHEVEUX: (255, 0, 255), MAILLOT: (0, 230, 255), BRASSARD: (40, 90, 255), LANIERE: (40, 220, 60),
           BOUCLIER: (255, 140, 0), EPEE: (255, 235, 0), EFFET: (255, 255, 255)}


def rgb(c):
    return int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16)


def hsv(c):
    return colorsys.rgb_to_hsv(c[0] / 255, c[1] / 255, c[2] / 255)


def borne(v, a, b):
    return max(a, min(b, v))


# La valeur du ton moyen de chaque zone dans le dessin : un ton plus clair ou plus sombre le reste dans la tenue.
REPERE = {CHEVEUX: .85, MAILLOT: .69, BRASSARD: .4, LANIERE: .4, BOUCLIER: .35, EPEE: .8, EFFET: .9}


def teindre(couleur, z, t):
    """La couleur d'un pixel de la zone [z] quand la pièce qui la colore a la teinte [t] (teinte, saturation, valeur) : RpgArt.shaia."""
    h, s, v = hsv(rgb(couleur))
    th, ts, tv = t
    if z == CHEVEUX:
        h, s, v = th, min(1, s * ts / .7), v * (.45 + .55 * tv)
    elif z == EFFET:
        # L'effet garde sa lumière : seule sa teinte change, avec un peu de la saturation de l'arme.
        h, s = th, min(1, ts * (.6 if v > .9 else .9))
    elif z == EPEE:
        # L'acier prend la couleur de l'arme sans perdre son éclat ; la garde et la poignée la prennent franchement.
        if couleur in ACIER:
            h, s, v = th, ts * (.25 if v > .9 else .5), min(1, v * (.75 + .3 * tv))
        else:
            h, s, v = th, min(1, ts * 1.05), min(1, v / .7 * borne(tv, .45, .9))
    elif couleur in ACIER or couleur in CERCLE:
        # Cordons, rivets, cerclage : un métal à peine teinté de la couleur de la pièce.
        h, s, v = th, min(1, ts * .45), min(1, v * (.8 + .3 * tv))
    else:
        ton = borne(tv, .35, .9)
        h, s, v = th, min(1, ts * (.95 if v < REPERE[z] * 1.5 else .55)), min(1, v / REPERE[z] * ton)
    r, g, b = colorsys.hsv_to_rgb(h, s, v)
    return round(r * 255), round(g * 255), round(b * 255)


def poser(toile, dessin, k, x, pied, tenue=None, zones_vives=False):
    grilles, zones, b, tete = dessin
    g, z = grilles[k], zones[k]
    for yy in range(b[1], b[3]):
        for xx in range(b[0], b[2]):
            c = g[yy][xx]
            if c is None:
                continue
            lettre = z[yy][xx]
            if zones_vives:
                couleur = TEINTES[lettre] if lettre else tuple(int(v * .35 + 150) for v in rgb(c))
            else:
                t = tenue.get(lettre) if tenue and lettre else None
                couleur = teindre(c, lettre, t) if t else rgb(c)
            px, py = x - tete[3] + xx - b[0], pied - tete[4] + yy - b[1]
            if 0 <= px < toile.width and 0 <= py < toile.height:
                toile.putpixel((px, py), couleur + (255,))


def controle(dessins, chemin, zoom=3):
    """Chaque image : le dessin, puis ses zones en couleurs franches (le reste pâli), animation par animation."""
    for nom, d in dessins.items():
        grilles, zones, b, tete = d
        w, h = b[2] - b[0], b[3] - b[1]
        n = len(grilles)
        par = 6
        rangs = (n + par - 1) // par
        toile = Image.new("RGBA", (par * (2 * w + 12), rangs * (h + 16)), (118, 134, 168, 255))
        dr = ImageDraw.Draw(toile)
        for k in range(n):
            ox = (k % par) * (2 * w + 12); oy = (k // par) * (h + 16)
            dr.text((ox + 2, oy + 1), str(k), fill=(255, 255, 255, 255))
            poser(toile, d, k, ox + tete[3], oy + 12 + tete[4])
            poser(toile, d, k, ox + w + 4 + tete[3], oy + 12 + tete[4], zones_vives=True)
        toile = toile.resize((toile.width * zoom, toile.height * zoom), Image.NEAREST)
        toile.save(os.path.join(chemin, f"zones_{nom}.png"))


def lire_pack(chemin, noms):
    """Quelques dessins d'une planche texte : nom -> première image RGBA."""
    out = {}
    lignes = open(chemin, encoding="utf-8").read().split("\n")
    i = 0
    while i < len(lignes):
        ligne = lignes[i].rstrip("\r")
        if not ligne.startswith("@"):
            i += 1
            continue
        tete = ligne[1:].split(" ")
        nombre, large, haut = int(tete[1]), int(tete[2]), int(tete[3])
        if tete[0] not in noms:
            i += 2 + nombre * haut
            continue
        palette = [x for x in lignes[i + 1].rstrip("\r")[1:].strip().split(" ") if x]
        i += 2
        im = Image.new("RGBA", (large, haut), (0, 0, 0, 0))
        for y in range(haut):
            x = 0
            compte = 0
            for ch in lignes[i + y].rstrip("\r"):
                if ch.isdigit():
                    compte = compte * 10 + int(ch)
                    continue
                n = compte or 1
                compte = 0
                if ch != ".":
                    for q in range(n):
                        if x + q < large:
                            im.putpixel((x + q, y), rgb(palette[ALPHABET.index(ch)]) + (255,))
                x += n
        i += nombre * haut
        out[tete[0]] = im
    return out


def blade(icone):
    """La couleur la plus présente d'une icône (RpgArt.blade)."""
    n = [0] * 13
    somme = [[0, 0, 0] for _ in range(13)]
    for p in icone.getdata():
        if p[3] < 128:
            continue
        h, s, v = hsv(p)
        if v < .35:
            continue
        q = 12 if s < .25 else min(11, int(h * 12))
        n[q] += 1
        for j in range(3):
            somme[q][j] += p[j]
    q = max(range(13), key=lambda j: n[j])
    return (176, 180, 192) if n[q] == 0 else tuple(somme[q][j] // n[q] for j in range(3))


TENUES = [("item_hat_3_3", "item_body_2_4", "item_gloves_1_2", "item_boots_0_5", "item_shield_1_3", "item_weapon_1_3"),
          ("item_hat_1_3", "item_body_0_6", "item_gloves_3_1", "item_boots_2_2", "item_shield_3_2", "item_weapon_3_2"),
          ("item_hat_4_5", "item_body_4_9", "item_gloves_4_7", "item_boots_4_4", "item_shield_4_6", "item_weapon_4_6"),
          ("item_hat_2_8", "item_body_1_12", "item_gloves_0_9", "item_boots_3_7", "item_shield_0_4", "item_weapon_0_4"),
          ("item_hat_0_2", "item_body_3_15", "item_gloves_2_11", "item_boots_1_10", "item_shield_2_9", "item_weapon_2_9")]


def proposition(dessins, chemin):
    """Shaia nue puis dans cinq tenues : les icônes portées à gauche, quelques images de chaque animation du pilote."""
    voulus = {n for t in TENUES for n in t}
    icones = lire_pack(os.path.join(ASSETS, "objets", "equipement.txt"), voulus)
    poses = [("shaia_idle", 0), ("shaia_run", 1), ("shaia_slash", 3), ("shaia_slash4", 5), ("shaia_sp_circle", 7), ("shaia_hurt", 0)]
    poses = [(n, k) for n, k in poses if n in dessins]
    lh = 140
    largeurs = [dessins[n][2][2] - dessins[n][2][0] for n, _ in poses]
    toile = Image.new("RGBA", (200 + sum(largeurs) + 8 * len(poses), lh * (1 + len(TENUES))), (118, 134, 168, 255))
    for r in range(1 + len(TENUES)):
        pied = r * lh + lh - 8
        tenue = None
        if r:
            noms = TENUES[r - 1]
            for q, n in enumerate(noms):
                if n in icones:
                    ic = icones[n]
                    toile.alpha_composite(ic, (4 + (q % 3) * 62 + (60 - ic.width) // 2, r * lh + 8 + (q // 3) * 62))
            couleurs = [hsv(blade(icones[n])) if n in icones else None for n in noms]
            # Un casque d'acier gris ne la fait pas grisonner : elle garde son blond.
            if couleurs[0] and couleurs[0][1] < .2:
                couleurs[0] = None
            tenue = dict(zip((CHEVEUX, MAILLOT, BRASSARD, LANIERE, BOUCLIER, EPEE), couleurs))
            tenue[EFFET] = tenue[EPEE]
        x = 200
        for (n, k), lw in zip(poses, largeurs):
            d = dessins[n]
            poser(toile, d, k, x + d[3][3], pied, tenue)
            x += lw + 8
    toile = toile.resize((toile.width * 2, toile.height * 2), Image.NEAREST)
    toile.save(chemin)


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    pilote = "--pilote" in sys.argv
    racine = args[0]
    dessins = preparer(racine, PILOTE if pilote else None)
    if not pilote:
        ecrire(dessins, ASSETS)
    if len(args) > 1:
        os.makedirs(args[1], exist_ok=True)
        controle(dessins, args[1])
        proposition(dessins, os.path.join(args[1], "tenues.png"))


if __name__ == "__main__":
    main()
