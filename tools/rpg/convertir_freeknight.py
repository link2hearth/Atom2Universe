"""Le chevalier du pack « FreeKnight_v1 » pour l'Aventure : ses planches, sa carte de zones, une planche de proposition.

    python -I tools/rpg/convertir_freeknight.py "<dossier FreeKnight_v1>" [dossier des planches de contrôle]
    python -I tools/rpg/convertir_freeknight.py "<dossier FreeKnight_v1>" texte fknight_run:2,3   (relevé en lettres)

C'est le second habit du héros (RpgState.heroSkin = 1, RpgArt.freeKnight). Le dessin de base est retouché ici : casque
redessiné (HEAUME), gantelet d'une seule matière (UNI), pli du coude assombri (SOMBRIR).
Écrit dans app/src/main/assets/pixel, au format de games/pixel/PxPack.kt :
  personnages/chevalier.txt        fknight_idle (10 images), fknight_run (10), fknight_slash (4), fknight_slash2 (6), fknight_fall (10 : la chute), fknight_hurt (3 : touché,
                             touché, à terre), dans les couleurs « Colour1 », sans contour ;
  personnages/chevalier_zones.txt  pour chaque animation un dessin `<animation>_zones` où chaque lettre marque une zone :
        a  casque     (la tête : couleur du casque porté)
        b  plaques    (l'acier clair de l'armure : couleur de l'armure)
        c  cuir       (mains, coudières, garde de l'épée : couleur des gants)
        d  bottes     (du genou au pied)
        e  lame       (l'épée et la traînée du coup : couleur de l'arme)
        f  écharpe    (la teinte franche de l'armure)
        g  ceinture   (ne change pas)
        h  corps      (le gris sombre sous les plaques : la couleur de l'armure, en sombre)
et, dans le dossier des planches de contrôle s'il est donné :
  controle_zones.png         chaque image en grand, et la même avec ses zones en couleurs franches ;
  proposition.png, gros_plan.png   le chevalier nu puis habillé de plusieurs tenues (teindre() imite RpgArt.freeKnight).

Les zones sont trouvées par les couleurs et la forme ; CORRECTIONS force une zone là où la règle se trompe.
"""
import colorsys
import os
import sys
from PIL import Image

ASSETS = os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))), "app", "src", "main", "assets", "pixel")
ALPHABET ="abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&()*+,-/:<=>?[]^_{|}"
LARGE, HAUT = 120, 80

# Les dix couleurs de « Colour1 ».
ACIER, SOMBRE, CLAIR, NOIR = "868273", "3a3836", "c7c7b0", "1a0e13"
ROUGE, ROUGE_OMBRE = "833c22", "481a13"
CUIR_NOIR, CUIR, CUIR_CLAIR = "362917", "69552a", "9f803f"
ECLAT = "e6e6d4"
METAL = {ACIER, SOMBRE, CLAIR, NOIR}
CUIRS = {CUIR_NOIR, CUIR, CUIR_CLAIR}
CASQUE, ARMURE, GANT, BOTTE, LAME, ECHARPE, CEINTURE, JAMBE = "abcdefgh"
# Le cimier : des pixels vides du dessin, au-dessus du casque, que RpgArt ne peint que si le casque porté a un
# plumet (sa couleur, puis son ombre vers la nuque). (tx, ty) dans le repère de HEAUME, ty négatif : au-dessus.
CRETE, CRETE_OMBRE = "i", "j"
CIMIER = ([(tx, -2, CRETE) for tx in (2, 3, 4)] + [(tx, -1, CRETE) for tx in (1, 2, 3, 4, 5)] + [(0, 0, CRETE), (1, 0, CRETE),
          (-1, 1, CRETE), (0, 1, CRETE), (-1, 2, CRETE_OMBRE), (0, 2, CRETE_OMBRE), (-1, 3, CRETE_OMBRE), (-1, 4, CRETE_OMBRE)])
# Les rangées vides gardées au-dessus de chaque animation, pour le cimier.
MARGE = 2

# nom -> liste de (planche, numéro d'image). La première image d'une animation donne le point des pieds.
ANIMATIONS = [
    ("fknight_idle", [("_Idle", k) for k in range(10)]),
    ("fknight_run", [("_Run", k) for k in range(10)]),
    ("fknight_slash", [("_AttackNoMovement", k) for k in range(4)]),
    ("fknight_slash2", [("_Attack2NoMovement", k) for k in range(6)]),
    ("fknight_hurt", [("_Hit", 0), ("_Hit", 0), ("_DeathNoMovement", 9)]),
    ("fknight_fall", [("_DeathNoMovement", k) for k in range(10)]),
]
# Par animation et par image : (zone ou ".", x0, y0, x1, y1) dans la toile de 120 × 80, bords compris, puis
# éventuellement les couleurs concernées (toutes sinon). Appliquées après la règle, dans l'ordre.
A, J, G, B, C_ = "b", "h", "c", "d", "g"
CORRECTIONS = {
    # Repos : les deux avant-bras, entre la coudière et la main (le même geste sur les dix images).
    "fknight_idle": {k: [(G, 45, 59, 48, 64, (A, J)), (G, 61, 58, 63, 63, (A, J)), (C_, 59, 59, 59, 62, (G,))] for k in range(10)},
    "fknight_slash": {
        # 0 : de dos, les bras levés : le dos est une seule plaque. 1 à 3 : l'avant-bras du bras arrière, les deux genoux.
        0: [(A, 49, 54, 57, 60, (G,))],
        1: [(G, 43, 57, 47, 60, (A,)), (G, 45, 56, 46, 56, (A,)), (B, 59, 69, 65, 71, (J,)), (B, 46, 69, 56, 71, (J,))],
        2: [(G, 44, 55, 50, 59, (A,)), (B, 60, 69, 66, 71, (J,)), (B, 48, 69, 57, 71, (J,))],
        3: [(G, 44, 54, 50, 58, (A,)), (B, 60, 69, 66, 71, (J,)), (B, 48, 69, 57, 71, (J,))],
    },
    "fknight_run": {
        # Par image : avant-bras du bras proche, avant-bras du bras du fond, liseré de cuir de la plaque de cuisse
        # (ce n'est pas un gant), genou rattaché à la botte.
        0: [(G, 45, 54, 47, 58, (A,)), (G, 64, 55, 68, 58, (A,)), (J, 50, 64, 55, 65, (G,), True), (J, 51, 66, 51, 67), (B, 58, 67, 63, 68, (J,))],
        1: [(J, 50, 62, 59, 65, (G, A), True), (J, 52, 60, 59, 61, (G,)), (G, 45, 57, 48, 60, (A,)), (G, 64, 58, 67, 61, (A,))],
        2: [(J, 54, 60, 61, 67, (G, A)), (J, 53, 60, 53, 62, (G, A)), (J, 55, 64, 56, 67, (G,), True), (G, 50, 60, 52, 64, (A, J)),
            (G, 53, 63, 53, 63), (G, 60, 60, 62, 62, (A, J)), (C_, 54, 60, 56, 62, (G,)), (B, 50, 68, 60, 79, (A, J))],
        3: [(G, 56, 59, 60, 62, (A, J)), (C_, 52, 59, 54, 61, (G,)), (B, 47, 68, 63, 78, (A, J)), (B, 60, 67, 62, 67, (A, J))],
        4: [(G, 62, 55, 66, 58, (A,)), (B, 50, 67, 55, 67, (J,))],
        5: [(A, 52, 53, 57, 58, (G,)), (G, 63, 55, 67, 58, (A,)), (G, 48, 56, 51, 60, (A, J)), (J, 49, 62, 55, 64, (G,), True), (J, 53, 59, 58, 62, (G,))],
        6: [(A, 52, 54, 56, 59, (G,)), (G, 49, 57, 52, 61, (A, J)), (G, 62, 57, 66, 60, (A,)), (J, 49, 62, 54, 66, (G,), True)],
        7: [(J, 51, 61, 53, 64, (G, A)), (J, 54, 63, 54, 64, (G,)), (G, 54, 61, 57, 62, (A, J)), (G, 55, 63, 57, 63, (A, J)), (J, 50, 66, 54, 67, (G,), True), (B, 47, 69, 58, 79, (A, J))],
        8: [(G, 48, 58, 50, 62, (A, J)), (G, 60, 57, 62, 62, (A, J)), (B, 56, 67, 60, 68, (J,))],
        9: [(G, 45, 54, 48, 58, (A,)), (G, 61, 57, 66, 60, (A, J))],
    },
    "fknight_slash2": {
        # Le second coup, de taille. 0 et 1 : l'élan, fendu comme le premier coup. 2 à 5 : debout, la lame basse.
        0: [(G, 42, 57, 46, 60, (A,)), (G, 44, 56, 45, 56, (A,)), (G, 62, 61, 66, 64, (A, J)), (G, 64, 59, 66, 61, (A, J)),
            (B, 58, 69, 64, 71, (J,)), (B, 46, 69, 55, 71, (J,))],
        1: [(G, 41, 57, 45, 60, (A,)), (G, 43, 56, 44, 56, (A,)), (G, 58, 60, 64, 63, (A, J)),
            (B, 58, 69, 64, 71, (J,)), (B, 46, 69, 55, 71, (J,))],
        2: [(G, 42, 59, 48, 64, (A, J)), (G, 65, 59, 70, 61, (A, J)), (J, 61, 63, 62, 65, (G,)), (B, 45, 78, 48, 79), (B, 62, 78, 67, 79)],
        3: [(G, 41, 59, 47, 64, (A, J)), (G, 64, 59, 68, 61, (A, J)), (B, 44, 77, 48, 79), (B, 62, 74, 67, 79, (A, J))],
        4: [(G, 39, 59, 46, 65, (A, J)), (G, 63, 59, 66, 61, (A, J)), (B, 46, 70, 53, 72, (J,)), (B, 59, 70, 64, 72, (J,))],
        5: [(G, 38, 61, 45, 65, (A, J)), (G, 61, 60, 65, 62, (A, J)), (B, 46, 70, 52, 72, (J,)), (B, 58, 70, 63, 72, (J,))],
    },
    "fknight_fall": {
        # La chute : il part à la renverse, roule, et finit couché la tête à gauche. Le corps tourne : la tête est
        # pointée dans TETES, puis tout est armure, les jambes et les bottes sont des bandes le long du corps.
        0: [(G, 38, 53, 41, 56, (A,)), (J, 46, 59, 60, 64, (G,), True), (J, 60, 66, 60, 67)],
        1: [(G, 38, 55, 40, 58, (A,))],
        2: [(A, 0, 0, 119, 79), (J, 52, 0, 62, 79), (B, 63, 0, 119, 79)],
        3: [(A, 0, 0, 119, 79), (J, 53, 0, 62, 79), (B, 63, 0, 119, 79)],
        4: [(A, 0, 0, 119, 79), (J, 49, 0, 59, 79), (B, 60, 0, 119, 79)],
        5: [(A, 0, 0, 119, 79), (J, 49, 0, 61, 79), (B, 62, 0, 119, 79), (B, 54, 59, 61, 64)],
        6: [(A, 0, 0, 119, 79), (J, 49, 0, 58, 79), (B, 59, 0, 119, 79), (B, 53, 58, 59, 63)],
        7: [(A, 0, 0, 119, 79), (J, 50, 0, 62, 79), (B, 63, 0, 119, 79)],
        8: [(A, 31, 68, 71, 79), (J, 52, 68, 71, 79), (B, 63, 72, 71, 79), (C_, 49, 75, 51, 79, (G,)), (G, 51, 70, 57, 71)],
        9: [(A, 31, 68, 71, 79), (J, 52, 68, 71, 79), (B, 63, 72, 71, 79), (C_, 49, 75, 51, 79, (G,)), (G, 51, 70, 57, 71)],
    },
    "fknight_hurt": {
        # À terre, couché sur le côté, la tête à gauche : rien n'y est debout, tout est pointé à la main.
        2: [(ARMURE, 31, 68, 71, 79), (JAMBE, 52, 68, 71, 79), (BOTTE, 63, 72, 71, 79), (C_, 49, 75, 51, 79, (G,)), (G, 51, 70, 57, 71)],
        # Touché : l'avant-bras proche ; la boucle de ceinture et le liseré de la plaque de cuisse ne sont pas des gants.
        0: [(G, 38, 53, 41, 56, (A,)), (J, 46, 59, 60, 64, (G,), True), (J, 60, 66, 60, 67)],
        1: [(G, 38, 53, 41, 56, (A,)), (J, 46, 59, 60, 64, (G,), True), (J, 60, 66, 60, 67)],
    },
}

VOISINS8 = [(dx, dy) for dx in (-1, 0, 1) for dy in (-1, 0, 1) if dx or dy]
VOISINS4 = [(1, 0), (-1, 0), (0, 1), (0, -1)]
# De combien de pixels une botte remonte depuis le bout du pied.
HAUT_BOTTE = 9
# La plus grande longueur d'un avant-bras, de la coudière à la main.
AVANT_BRAS = 7
# La taille, là où la règle ne trouve pas la ceinture : (animation, image) -> (y, x0, x1), le haut de la ceinture.
TAILLE = {
    ("fknight_run", 2): (60, 53, 60), ("fknight_run", 3): (59, 51, 55), ("fknight_run", 7): (61, 51, 58),
}


def image(racine, couleur, planche, k):
    """Une image de 120 × 80 : grille de couleurs hexa ou None."""
    im = Image.open(os.path.join(racine, couleur, "NoOutline", "120x80_PNGSheets", planche + ".png")).convert("RGBA")
    px = im.load()
    return [[("%02x%02x%02x" % px[k * LARGE + x, y][:3]) if px[k * LARGE + x, y][3] >= 128 else None for x in range(LARGE)]
            for y in range(HAUT)]


def taches(grille, dedans, voisins=VOISINS8):
    vus = set()
    out = []
    for y in range(HAUT):
        for x in range(LARGE):
            if (x, y) in vus or not dedans(x, y):
                continue
            tache = {(x, y)}
            pile = [(x, y)]
            while pile:
                a, b = pile.pop()
                for dx, dy in voisins:
                    q = (a + dx, b + dy)
                    if 0 <= q[0] < LARGE and 0 <= q[1] < HAUT and q not in tache and dedans(*q):
                        tache.add(q)
                        pile.append(q)
            vus |= tache
            out.append(tache)
    return out


# Le casque redessiné : un heaume à visière fendue, à la place des deux reflets qui lui faisaient de gros yeux.
# Calé sur le haut et sur le côté du visage (à droite) de la tête trouvée dans chaque image ; A acier, C reflet,
# S sombre, N la fente noire. Un pixel de tête hors du modèle prend le sombre.
HEAUME = ["..AAAA.",
          ".AAACAS",
          ".AAAAAS",
          "SAAAAAA",
          "SAANNNN",
          "SSAAAAS",
          ".NSAAAS",
          "..NSASN"]
TONS = {"A": ACIER, "C": CLAIR, "S": SOMBRE, "N": NOIR}
# Les images où la tête n'est pas debout : (x0, y0, x1, y1) de la tête, et le heaume y est seulement lissé.
TETES = {("fknight_hurt", 2): (31, 72, 38, 79),
         ("fknight_fall", 2): (38, 50, 45, 56), ("fknight_fall", 3): (35, 54, 41, 59), ("fknight_fall", 4): (31, 69, 38, 76),
         ("fknight_fall", 5): (31, 72, 38, 79), ("fknight_fall", 6): (31, 71, 38, 78), ("fknight_fall", 7): (31, 72, 38, 79),
         ("fknight_fall", 8): (31, 72, 38, 79), ("fknight_fall", 9): (31, 72, 38, 79)}


def trouver_tete(nom, numero, g, lame):
    if (nom, numero) in TETES:
        x0, y0, x1, y1 = TETES[(nom, numero)]
        return {(x, y) for y in range(y0, y1 + 1) for x in range(x0, x1 + 1) if g[y][x] in METAL}
    metal = [(x, y) for y in range(HAUT) for x in range(LARGE) if g[y][x] in METAL and (x, y) not in lame]
    sommet = min(metal, key=lambda p: (p[1], p[0]))
    for t in taches(g, lambda x, y: g[y][x] in METAL and (x, y) not in lame and sommet[1] <= y <= sommet[1] + 7
                    and abs(x - sommet[0] - 2) <= 6, VOISINS4):
        if sommet in t:
            return t
    return set()


def trouver_lame(g, hors=()):
    lame = {(x, y) for y in range(HAUT) for x in range(LARGE) if g[y][x] == ECLAT}

    def exclu(x, y):
        return any(x0 <= x <= x1 and y0 <= y <= y1 for x0, y0, x1, y1 in hors)

    for t in taches(g, lambda x, y: g[y][x] in (CLAIR, ECLAT) and not exclu(x, y), VOISINS4):
        if len(t) >= 15:
            lame |= t
    return lame


def coiffer(nom, numero, g):
    """Redessine le casque dans l'image [g] (sur place) et rend les pixels de la tête."""
    tete = trouver_tete(nom, numero, g, trouver_lame(g, PAS_LAME.get((nom, numero), ())))
    if not tete:
        return tete
    if (nom, numero) in TETES:
        # Couché : pas de visage à montrer, un heaume lisse, clair sur le dessus.
        haut = min(p[1] for p in tete)
        for (x, y) in tete:
            if g[y][x] == CLAIR:
                g[y][x] = CLAIR if y <= haut + 1 else ACIER
        return tete
    haut = min(p[1] for p in tete)
    droite = max(p[0] for p in tete if p[1] <= haut + 5)
    for (x, y) in tete:
        tx, ty = 6 - (droite - x), y - haut
        ton = HEAUME[ty][tx] if 0 <= ty < len(HEAUME) and 0 <= tx < 7 else "."
        if ton == ".":
            ton = "S" if ty < 6 else "N"
        g[y][x] = TONS[ton]
    return tete


def geodesie(depart, passe):
    """La distance de chaque pixel aux pixels de [depart], en ne marchant que là où passe(x, y) est vrai."""
    dist = {p: 0 for p in depart}
    file = list(depart)
    i = 0
    while i < len(file):
        a, b = file[i]
        i += 1
        for dx, dy in VOISINS8:
            q = (a + dx, b + dy)
            if q not in dist and 0 <= q[0] < LARGE and 0 <= q[1] < HAUT and passe(*q):
                dist[q] = dist[(a, b)] + 1
                file.append(q)
    return dist


def zones_de(nom, numero, g, tete):
    zone = [[None] * LARGE for _ in range(HAUT)]

    def c(x, y):
        return g[y][x] if 0 <= x < LARGE and 0 <= y < HAUT else None

    lame = trouver_lame(g, PAS_LAME.get((nom, numero), ()))
    # Le cuir. La ceinture est une tache de cuir sans ton clair, prise entre le torse et les jambes.
    ceintures, cuirs = [], []
    for t in taches(g, lambda x, y: g[y][x] in CUIRS):
        colonnes = {}
        for (x, y) in t:
            a, b = colonnes.get(x, (y, y))
            colonnes[x] = (min(a, y), max(b, y))
        dessus = sum(1 for x, (a, b) in colonnes.items() if c(x, a - 1) in METAL and (x, a - 1) not in tete)
        dessous = sum(1 for x, (a, b) in colonnes.items() if c(x, b + 1) in METAL)
        clair = sum(1 for (x, y) in t if g[y][x] == CUIR_CLAIR)
        large = len(colonnes)
        if clair == 0 and large >= 3 and dessus * 3 >= large * 2 and dessous * 3 >= large * 2:
            ceintures.append(t)
        else:
            cuirs.append(t)
    corps = {(x, y) for y in range(HAUT) for x in range(LARGE) if g[y][x] in METAL and (x, y) not in lame and (x, y) not in tete}
    # D'abord tout le corps est armure (torse, épaules, bras) ; les jambes, les gants et les bottes viennent dessus.
    for (x, y) in corps:
        zone[y][x] = ARMURE
    # Une seule ceinture : celle que TAILLE désigne, sinon la candidate la plus proche de l'aplomb du corps ; les
    # autres taches (coudière dans l'ombre, main du bras du fond) sont du cuir comme les autres.
    milieu = sum(p[0] for p in corps) / max(1, len(corps))
    taille = TAILLE.get((nom, numero))
    if taille:
        y0, x0, x1 = taille
        # La ceinture y touche le cuir d'un bras : elle est pointée dans CORRECTIONS, pas trouvée ici.
        choisie = []
        depart = {(x, y0) for x in range(x0, x1 + 1) if (x, y0) in corps or g[y0][x] in CUIRS}
    else:
        choisie = sorted(ceintures, key=lambda t: abs(sum(p[0] for p in t) / len(t) - milieu))[:1]
        depart = set(choisie[0]) if choisie else set()
    cuirs = [t for t in ceintures + cuirs if t not in choisie]
    ceintures = choisie
    if depart:
        bas = min(p[1] for p in depart)
        jambes = geodesie(depart, lambda x, y: y >= bas and (x, y) in corps)
        for p, d in jambes.items():
            if d > 0:
                zone[p[1]][p[0]] = JAMBE
        # Le bout de chaque jambe : les pixels plus loin de la ceinture que tous leurs voisins. La botte remonte de là.
        bouts = [p for p, d in jambes.items() if d >= 12 and all(jambes.get((p[0] + dx, p[1] + dy), 0) <= d for dx, dy in VOISINS8)]
        for p, d in geodesie(bouts, lambda x, y: jambes.get((x, y), 0) >= 8).items():
            if d <= HAUT_BOTTE:
                zone[p[1]][p[0]] = BOTTE
    else:
        pass
    # Les gantelets : le cuir (coudière, main, garde de l'épée) et l'avant-bras d'acier pris entre une coudière et
    # une main, c'est-à-dire le plus court chemin de métal entre deux taches de cuir proches.
    champs = [geodesie(t, lambda x, y: (x, y) in corps) for t in cuirs]
    for i in range(len(cuirs)):
        for j in range(i + 1, len(cuirs)):
            # La distance entre les deux taches : le plus petit champ de l'une au bord de l'autre.
            bord = [champs[i][(x + dx, y + dy)] for (x, y) in cuirs[j] for dx, dy in VOISINS8 if (x + dx, y + dy) in corps and (x + dx, y + dy) in champs[i]]
            if not bord:
                continue
            long = min(bord) + 1
            if long > AVANT_BRAS:
                continue
            for p in corps:
                if p in champs[i] and p in champs[j] and champs[i][p] + champs[j][p] <= long:
                    zone[p[1]][p[0]] = GANT
    for t in cuirs:
        for (x, y) in t:
            zone[y][x] = GANT
    for t in ceintures:
        for (x, y) in t:
            zone[y][x] = CEINTURE
    for (x, y) in tete:
        zone[y][x] = CASQUE
    for (x, y) in lame:
        zone[y][x] = LAME
    for y in range(HAUT):
        for x in range(LARGE):
            if g[y][x] in (ROUGE, ROUGE_OMBRE):
                zone[y][x] = ECHARPE
    for regle in CORRECTIONS.get(nom, {}).get(numero, []):
        z, x0, y0, x1, y1 = regle[:5]
        seules = regle[5] if len(regle) > 5 else None
        cuir = z in (GANT, CEINTURE) or (len(regle) > 6 and regle[6])
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                if g[y][x] is not None and (x, y) not in lame and (x, y) not in tete and g[y][x] not in (ROUGE, ROUGE_OMBRE) \
                        and (seules is None or zone[y][x] in seules) and (cuir or g[y][x] not in CUIRS):
                    zone[y][x] = None if z == "." else z
    # La coudière du bras proche (à gauche de l'image) : du cuir, mais elle tient à l'armure, pas au gantelet.
    for nomc, numeros, x0, y0, x1, y1 in COUDIERES:
        if nomc == nom and numero in numeros:
            pad = {(x, y) for y in range(y0, y1 + 1) for x in range(x0, x1 + 1) if g[y][x] in CUIRS and zone[y][x] == GANT}
            # Le gantelet s'arrête au coude : de la coudière, seul le revers (les MANCHETTE pixels qui touchent
            # l'avant-bras) reste au gant ; le haut, vers l'épaule, passe à l'armure.
            bord = [p for p in pad if any(zone[p[1] + dy][p[0] + dx] == GANT and (p[0] + dx, p[1] + dy) not in pad
                                           and g[p[1] + dy][p[0] + dx] != NOIR for dx, dy in VOISINS4)]
            loin = geodesie(bord, lambda x, y: (x, y) in pad)
            for (x, y) in pad:
                if loin.get((x, y), 99) >= MANCHETTE:
                    zone[y][x] = ARMURE
    return zone


# (animation, images, x0, y0, x1, y1) : seuls les pixels de cuir du rectangle sont pris.
COUDIERES = [
    ("fknight_idle", range(10), 45, 55, 49, 59), ("fknight_idle", range(10), 59, 54, 61, 59),
    ("fknight_run", (0,), 45, 52, 50, 54), ("fknight_run", (1,), 46, 54, 51, 57), ("fknight_run", (2,), 50, 56, 53, 60),
    ("fknight_run", (3,), 54, 56, 57, 60), ("fknight_run", (4,), 51, 52, 52, 54), ("fknight_run", (5,), 47, 53, 51, 56),
    ("fknight_run", (6,), 49, 54, 52, 57), ("fknight_run", (7,), 53, 58, 55, 61), ("fknight_run", (8,), 49, 55, 52, 58),
    ("fknight_run", (9,), 47, 52, 50, 55),
    ("fknight_slash", (1,), 47, 54, 51, 57), ("fknight_slash", (2, 3), 48, 53, 52, 56),
    ("fknight_hurt", (0, 1), 40, 51, 46, 54),
    ("fknight_slash2", (0,), 45, 54, 49, 58), ("fknight_slash2", (1,), 44, 54, 48, 58), ("fknight_slash2", (2,), 46, 56, 51, 59),
    ("fknight_slash2", (3,), 45, 56, 50, 59), ("fknight_slash2", (4,), 44, 56, 49, 59), ("fknight_slash2", (5,), 41, 56, 48, 60),
]
# Le pli du coude, pointé par le propriétaire le 21/11 : ce cuir clair ne doit plus avoir le ton du gant mais le
# ton sombre de la manche du bras du fond. Ce qui reste de la coudière (COUDIERES) et les taches claires au coude
# du bras passé devant le ventre ou tendu vers l'avant (MANCHES) sont repeints d'un cran plus sombre.
MANCHES = [
    ("fknight_run", (4,), 57, 55, 61, 58), ("fknight_run", (5,), 58, 55, 62, 59), ("fknight_run", (6,), 57, 56, 62, 61),
    ("fknight_slash", (1,), 62, 57, 67, 62), ("fknight_slash", (2, 3), 63, 58, 68, 63),
    ("fknight_slash2", (0,), 60, 55, 65, 61), ("fknight_slash2", (1,), 59, 54, 63, 60),
]
# Le clair qui touche la traînée du coup sans en faire partie (la boucle de la ceinture) : (animation, image) -> rectangles.
PAS_LAME = {("fknight_slash2", 2): [(58, 64, 61, 65)]}
SOMBRIR = {CUIR_CLAIR: CUIR, CUIR: CUIR_NOIR}
# Combien de pixels de la coudière restent au gantelet, comptés depuis l'avant-bras.
MANCHETTE = 2
# Le dessin de base est repris pour que chaque pièce soit d'une seule matière (demande du 21/11 : plus de coudière
# d'une autre couleur). Le gantelet : son acier (l'avant-bras) est repeint en cuir. L'armure : le cuir du haut du
# bras est repeint en acier.
UNI = {CLAIR: CUIR_CLAIR, ACIER: CUIR_CLAIR, SOMBRE: CUIR}
UNI_ARMURE = {CUIR_CLAIR: ACIER, CUIR: SOMBRE, CUIR_NOIR: SOMBRE}


def texte(dessins, quoi):
    """Les images demandées (« fknight_run:0,2 ») en lettres : les couleurs à gauche, les zones à droite, avec les coordonnées de la toile."""
    lettres = {ACIER: "a", SOMBRE: "s", CLAIR: "c", NOIR: "n", ROUGE: "r", ROUGE_OMBRE: "R", CUIR_NOIR: "u", CUIR: "v", CUIR_CLAIR: "w", ECLAT: "e"}
    for spec in quoi:
        nom, _, liste = spec.partition(":")
        grilles, zones, b, tete = dessins[nom]
        for k in ([int(v) for v in liste.split(",")] if liste else range(len(grilles))):
            g, z = grilles[k], zones[k]
            ys = [y for y in range(HAUT) if any(g[y][x] is not None and z[y][x] != LAME for x in range(LARGE))]
            xs = [x for x in range(LARGE) if any(g[y][x] is not None and z[y][x] != LAME for y in range(HAUT))]
            x0, x1 = min(xs), max(xs) + 1
            print("--", nom, k, "x", x0, "à", x1 - 1)
            regle = "".join(str(x // 10 % 10) if x % 10 == 0 else str(x % 10) for x in range(x0, x1))
            print("    " + regle + "   " + regle)
            for y in range(min(ys), max(ys) + 1):
                print(f"{y:3d} " + "".join("." if g[y][x] is None else lettres[g[y][x]] for x in range(x0, x1)) + "   "
                      + "".join("." if g[y][x] is None else (z[y][x] or "?") for x in range(x0, x1)))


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


def boite(grilles):
    xs = [x for g in grilles for y in range(HAUT) for x in range(LARGE) if g[y][x] is not None]
    ys = [y for g in grilles for y in range(HAUT) for x in range(LARGE) if g[y][x] is not None]
    return min(xs), min(ys), max(xs) + 1, max(ys) + 1


def preparer(racine, couleur="Colour1"):
    """nom -> (images, zones, boîte, en-tête)."""
    out = {}
    pieds = None
    for nom, liste in ANIMATIONS:
        grilles = [image(racine, couleur, planche, k) for planche, k in liste]
        if pieds is None:
            repos = boite(grilles[:1])
            pieds = ((repos[0] + repos[2]) // 2, repos[3], repos[2] - repos[0], repos[3] - repos[1])
        b = boite(grilles)
        b = (b[0], max(0, b[1] - MARGE), b[2], b[3])
        tete = [len(grilles), b[2] - b[0], b[3] - b[1], pieds[0] - b[0], pieds[1] - b[1], pieds[2], pieds[3], 0]
        out[nom] = (grilles, None, b, tete)
    return out


def ecrire(dessins, sortie):
    lignes = ["; Le chevalier du pack FreeKnight_v1 (couleurs « Colour1 », sans contour) : repos, course, coup, touché et à terre.",
              "; Fabriqué par convertir_freeknight.py. Ne pas retoucher à la main.", ""]
    cartes = ["; Les zones du chevalier FreeKnight, image par image : a casque, b plaques, c cuir (gants), d bottes, e lame et traînée,",
              "; f écharpe, g ceinture, h corps sombre. Fabriqué par convertir_freeknight.py : corriger CORRECTIONS et le relancer.", ""]
    for nom, (grilles, zones, b, tete) in dessins.items():
        palette = []
        for g in grilles:
            for y in range(b[1], b[3]):
                for x in range(b[0], b[2]):
                    if g[y][x] is not None and g[y][x] not in palette:
                        palette.append(g[y][x])
        lignes.append("@" + nom + " " + " ".join(str(v) for v in tete))
        lignes.append("~" + " ".join(palette))
        cartes.append("@" + nom + "_zones " + " ".join(str(v) for v in tete))
        cartes.append("~000001 000002 000003 000004 000005 000006 000007 000008 000009 00000a")
        for g, z in zip(grilles, zones):
            for y in range(b[1], b[3]):
                lignes.append(rangee(["." if g[y][x] is None else ALPHABET[palette.index(g[y][x])] for x in range(b[0], b[2])]))
                cartes.append(rangee([z[y][x] or "." for x in range(b[0], b[2])]))
        lignes.append("")
        cartes.append("")
    for fichier, texte in (("personnages/chevalier.txt", lignes), ("personnages/chevalier_zones.txt", cartes)):
        with open(os.path.join(sortie, fichier), "w", encoding="utf-8", newline="\n") as f:
            f.write("\n".join(texte))


TEINTES = {CASQUE: (255, 0, 255), ARMURE: (0, 230, 255), GANT: (40, 90, 255), BOTTE: (40, 220, 60), LAME: (255, 235, 0),
           ECHARPE: (255, 60, 60), CEINTURE: (255, 255, 255), JAMBE: (255, 130, 20)}


def rgb(c):
    return tuple(int(c[j:j + 2], 16) for j in (0, 2, 4))


def controle(dessins, chemin):
    zoom = 6
    bandes = []
    for nom, (grilles, zones, b, tete) in dessins.items():
        large, haut = b[2] - b[0], b[3] - b[1]
        bande = Image.new("RGB", (len(grilles) * (large + 2) * zoom, (2 * haut + 3) * zoom), (118, 134, 168))
        for k, (g, z) in enumerate(zip(grilles, zones)):
            for y in range(haut):
                for x in range(large):
                    c = g[b[1] + y][b[0] + x]
                    if c is None:
                        continue
                    marque = TEINTES.get(z[b[1] + y][b[0] + x], tuple(v // 3 + 30 for v in rgb(c)))
                    for (dessus, couleur) in ((0, rgb(c)), (haut + 2, marque)):
                        x0 = (k * (large + 2) + 1 + x) * zoom
                        y0 = (dessus + 1 + y) * zoom
                        bande.paste(couleur, (x0, y0, x0 + zoom, y0 + zoom))
        bandes.append(bande)
    total = Image.new("RGB", (max(x.width for x in bandes), sum(x.height for x in bandes)), (118, 134, 168))
    y = 0
    for x in bandes:
        total.paste(x, (0, y))
        y += x.height
    total.save(chemin)
    print(chemin, total.size)


# ── La proposition : le chevalier teint par son équipement, comme RpgArt le fera. ──

def lire_pack(chemin, noms):
    """Quelques dessins d'une planche texte : nom -> (première image RGBA, en-tête)."""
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
        images = []
        for _ in range(nombre):
            im = Image.new("RGBA", (large, haut), (0, 0, 0, 0))
            for y in range(haut):
                x = 0
                compte = 0
                for ch in lignes[i].rstrip("\r"):
                    if ch.isdigit():
                        compte = compte * 10 + int(ch)
                        continue
                    n = compte or 1
                    compte = 0
                    if ch != ".":
                        for k in range(n):
                            if x + k < large:
                                im.putpixel((x + k, y), rgb(palette[ALPHABET.index(ch)]) + (255,))
                    x += n
                i += 1
            images.append(im)
        out[tete[0]] = (images, [int(v) for v in tete[1:]])
    return out


def hsv(c):
    return colorsys.rgb_to_hsv(c[0] / 255, c[1] / 255, c[2] / 255)


def blade(icone):
    """La couleur la plus présente d'une icône (RpgArt.blade) : la moyenne de sa famille de teintes la plus fournie."""
    n = [0] * 13
    somme = [[0, 0, 0] for _ in range(13)]
    for p in icone.getdata():
        if p[3] < 128:
            continue
        h, s, v = hsv(p)
        if v < .35:
            continue
        k = 12 if s < .25 else min(11, int(h * 12))
        n[k] += 1
        for j in range(3):
            somme[k][j] += p[j]
    k = max(range(13), key=lambda j: n[j])
    return (176, 180, 192) if n[k] == 0 else tuple(somme[k][j] // n[k] for j in range(3))


def dye(icone):
    """La teinte franche la plus présente d'une icône (RpgArt.dye)."""
    compte = {}
    teintes = [0] * 12
    total = 0
    for p in icone.getdata():
        if p[3] < 128:
            continue
        total += 1
        compte[p[:3]] = compte.get(p[:3], 0) + 1
        h, s, v = hsv(p)
        if s > .4 and v > .3:
            teintes[min(11, int(h * 12))] += 1
    teinte = max(range(12), key=lambda j: teintes[j])
    vive = teintes[teinte] * 12 >= total
    best, best_n = (0, 0, 0), 0
    for c, n in compte.items():
        ok = max(c) >= 90
        if ok and vive:
            h, s, v = hsv(c)
            ok = s > .4 and v > .3 and min(11, int(h * 12)) == teinte
        if ok and n > best_n:
            best, best_n = c, n
    return best


def casque(icone):
    """Le corps d'un casque et son cimier (RpgArt.helmParts) : (couleur du corps, couleur du plumet ou None).

    Un plumet, une crête, des plumes : une famille de teinte vive, différente du corps, posée en haut de l'icône.
    Sans cela blade() prenait le rouge d'un panache pour la couleur de tout le casque."""
    pixels = [(x, y, icone.getpixel((x, y))) for y in range(icone.height) for x in range(icone.width)]
    pixels = [(x, y, q) for (x, y, q) in pixels if q[3] >= 128 and max(q[:3]) >= 26]
    if not pixels:
        return (176, 180, 192), None
    haut = min(y for _, y, _ in pixels)
    bas = max(y for _, y, _ in pixels)
    etendue = max(1, bas - haut)

    def famille(q):
        h, s, v = hsv(q)
        return 12 if s < .25 or v < .25 else min(11, int(h * 12))

    def vif(q):
        h, s, v = hsv(q)
        return s > .45 and v > .35

    total = len(pixels)
    par = {}
    for x, y, q in pixels:
        par.setdefault(famille(q), []).append((x, y, q))
    cimier, cimier_k = None, None
    for k, liste in par.items():
        if k == 12:
            continue
        vifs = [(x, y, q) for (x, y, q) in liste if vif(q)]
        if len(vifs) * 100 < total * CIMIER_MIN or len(liste) * 100 > total * CIMIER_MAX:
            continue
        milieu = sum(y for _, y, _ in vifs) / len(vifs)
        en_haut = sum(1 for _, y, _ in vifs if (y - haut) <= etendue * .5)
        if (milieu - haut) > etendue * CIMIER_HAUT or en_haut * 100 < len(vifs) * 55 or min(y for _, y, _ in vifs) - haut > etendue * .15:
            continue
        if cimier_k is None or len(vifs) > len(cimier):
            cimier, cimier_k = vifs, k
    reste = {k: v for k, v in par.items() if cimier_k is None or (k != cimier_k and (k == 12 or min((k - cimier_k) % 12, (cimier_k - k) % 12) > 1))}
    if not reste:
        reste, cimier, cimier_k = par, None, None
    corps = max(reste.values(), key=len)
    if cimier_k is not None and len(corps) * 100 < total * 20:
        # Trop peu de casque sous le « plumet » : c'est le casque lui-même qui est de cette couleur.
        corps, cimier = max(par.values(), key=len), None

    def moyenne(liste):
        return tuple(sum(q[j] for _, _, q in liste) // len(liste) for j in range(3))

    return moyenne(corps), (moyenne(cimier) if cimier else None)


# Un cimier : au moins tant de pour cent de l'icône en pixels vifs, au plus tant de pour cent pour sa famille de
# teinte, et le milieu de ses pixels dans cette part haute de l'icône.
CIMIER_MIN, CIMIER_MAX, CIMIER_HAUT = 5, 45, .5


def revue_casques(dessins, assets, chemin):
    """Tous les casques : l'icône, la couleur du corps, celle du cimier s'il y en a un, et le chevalier coiffé."""
    noms = []
    for ligne in open(os.path.join(assets, "objets/equipement.txt"), encoding="utf-8"):
        if ligne.startswith("@item_hat_"):
            noms.append(ligne[1:].split(" ")[0])
    icones = lire_pack(os.path.join(assets, "objets/equipement.txt"), set(noms))
    colonnes = 8
    cw, ch = 96, 50
    toile = Image.new("RGBA", (colonnes * cw, ((len(noms) + colonnes - 1) // colonnes) * ch), (118, 134, 168, 255))
    for i, n in enumerate(noms):
        x0, y0 = (i % colonnes) * cw, (i // colonnes) * ch
        ic = icones[n][0][0]
        corps, cimier = casque(ic)
        if ic.width > 36:
            ic = ic.resize((ic.width // 2, ic.height // 2), Image.NEAREST)
        toile.alpha_composite(ic, (x0 + 2 + (32 - ic.width) // 2, y0 + 46 - ic.height))
        toile.paste(corps + (255,), (x0 + 38, y0 + 34, x0 + 48, y0 + 44))
        if cimier:
            toile.paste(cimier + (255,), (x0 + 38, y0 + 22, x0 + 48, y0 + 32))
        poser(toile, dessins["fknight_idle"], 0, x0 + 66, y0 + 46, {CASQUE: hsv(corps), CRETE: cimier})
        poser(toile, dessins["fknight_run"], 4, x0 + 82, y0 + 46, {CASQUE: hsv(corps), CRETE: cimier}) if False else None
    toile = toile.resize((toile.width * 3, toile.height * 3), Image.NEAREST)
    toile.save(chemin)
    print(chemin, toile.size, len(noms), "casques")


def borne(v, a, b):
    return max(a, min(b, v))


def teindre(couleur, z, t):
    """La couleur d'un pixel de la zone [z] quand la pièce qui la colore a la teinte [t] (teinte, saturation, valeur)."""
    h, s, v = hsv(rgb(couleur))
    th, ts, tv = t
    if couleur == NOIR and z in (CASQUE, CEINTURE, ECHARPE, None):
        # La fente de la visière et les traits hors des pièces restent noirs.
        return rgb(couleur)
    if z in (CASQUE, ARMURE, BOTTE, GANT) and couleur in METAL:
        # Quatre tons d'une même pièce : le reflet, la couleur, son ombre, et le creux, qui n'est plus un noir pur
        # mais le ton le plus sombre de la pièce. Le reflet du casque est retenu : sur le front il faisait une tache blanche.
        # Un casque sombre reste sombre : son ton descend plus bas que celui des autres pièces.
        ton = borne(tv, .3 if z == CASQUE else .55, .8)
        if couleur == CLAIR:
            h, s, v = (th, ts * .75, min(1, ton * 1.18)) if z == CASQUE else (th, ts * .5, min(1, ton * 1.4))
        elif couleur == ACIER:
            h, s, v = th, min(1, ts * .9), ton
        elif couleur == SOMBRE:
            h, s, v = th, min(1, ts * .95), ton * .55
        else:
            h, s, v = th, min(1, ts * .9), ton * .34
    elif z == ARMURE and couleur in CUIRS:
        # La coudière : le cuir de l'armure, dans ses tons à elle.
        ton = borne(tv, .55, .8)
        h, s, v = th, min(1, ts * .9), ton * {CUIR_CLAIR: 1.0, CUIR: .7}.get(couleur, .45)
    elif z == JAMBE:
        # Les cuisses : la couleur de l'armure, plus sombre et moins colorée que le torse, mais sans noir pur.
        ton = borne(tv, .55, .8)
        h, s = th, ts * .6
        v = ton * {CLAIR: .95, ACIER: .72, SOMBRE: .46}.get(couleur, .3)
    elif z == GANT:
        h, s, v = th, min(1, ts), min(1, v / .62 * max(tv, .6))
    elif z == ECHARPE:
        h, s, v = th, ts, min(1, v / .51 * borne(tv, .45, .85))
    elif z == LAME:
        h, s, v = th, (ts * .35 if couleur == ECLAT else ts * .75), (1 if couleur == ECLAT else .88)
    else:
        return rgb(couleur)
    r, g, b = colorsys.hsv_to_rgb(h, s, v)
    return (round(r * 255), round(g * 255), round(b * 255))


def poser(toile, dessin, k, x, pied, tenue=None):
    """Pose l'image [k] du dessin, les pieds en ([x], [pied]), teinte par la tenue (zone -> teinte hsv)."""
    grilles, zones, b, tete = dessin
    g, z = grilles[k], zones[k]
    for yy in range(b[1], b[3]):
        for xx in range(b[0], b[2]):
            c = g[yy][xx]
            if c is None:
                # Le cimier, seulement si le casque porté en a un.
                cimier = tenue.get(CRETE) if tenue else None
                if z[yy][xx] not in (CRETE, CRETE_OMBRE) or not cimier:
                    continue
                couleur = cimier if z[yy][xx] == CRETE else tuple(v * 62 // 100 for v in cimier)
            else:
                t = tenue.get(z[yy][xx]) if tenue else None
                couleur = teindre(c, z[yy][xx], t) if t else rgb(c)
            px, py = x - tete[3] + xx - b[0], pied - tete[4] + yy - b[1]
            if 0 <= px < toile.width and 0 <= py < toile.height:
                toile.putpixel((px, py), couleur + (255,))


def proposition(dessins, autres, assets, chemin):
    tenues = [("item_hat_3_3", "item_body_2_4", "item_gloves_1_2", "item_boots_0_5", "item_weapon_1_3"),
              ("item_hat_1_3", "item_body_0_6", "item_gloves_3_1", "item_boots_2_2", "item_weapon_3_2"),
              ("item_hat_4_5", "item_body_4_9", "item_gloves_4_7", "item_boots_4_4", "item_weapon_4_6"),
              ("item_hat_2_8", "item_body_1_12", "item_gloves_0_9", "item_boots_3_7", "item_weapon_0_4"),
              ("item_hat_0_2", "item_body_3_15", "item_gloves_2_11", "item_boots_1_10", "item_weapon_2_9"),
              ("item_hat_3_10", "item_body_2_20", "item_gloves_1_20", "item_boots_0_15", "item_weapon_1_11")]
    voulus = {n for t in tenues for n in t}
    icones = lire_pack(os.path.join(assets, "objets/equipement.txt"), voulus)
    manque = voulus - set(icones)
    if manque:
        print("icônes absentes :", sorted(manque))
    actuels = lire_pack(os.path.join(assets, "personnages/aventure_heros_et_monstres.txt"), {"knight_idle", "sword_idle"})
    lignes = 2 + len(tenues)
    cw, ch = 520, 56
    toile = Image.new("RGBA", (cw, lignes * ch), (118, 134, 168, 255))
    for r in range(lignes):
        pied = r * ch + 52
        jeu = dessins if r != 1 else autres
        tenue = None
        if r >= 2:
            noms = tenues[r - 2]
            for k, n in enumerate(noms):
                if n not in icones:
                    continue
                ic = icones[n][0][0]
                if ic.width > 36:
                    ic = ic.resize((ic.width // 2, ic.height // 2), Image.NEAREST)
                toile.alpha_composite(ic, (4 + k * 30 + (28 - ic.width) // 2, pied - 4 - ic.height))
            def teinte(n, fn):
                return hsv(fn(icones[n][0][0])) if n in icones else None
            armure = teinte(noms[1], blade)
            corps, cimier = casque(icones[noms[0]][0][0])
            tenue = {CASQUE: hsv(corps), CRETE: cimier, ARMURE: armure, JAMBE: armure, ECHARPE: teinte(noms[1], dye),
                     GANT: teinte(noms[2], blade), BOTTE: teinte(noms[3], blade), LAME: teinte(noms[4], blade)}
        else:
            # À côté des deux versions nues : le héros et l'héroïne d'aujourd'hui, à la même échelle.
            for k, n in enumerate(("knight_idle", "sword_idle") if r == 0 else ()):
                im, t = actuels[n][0][0], actuels[n][1]
                toile.alpha_composite(im, (40 + k * 50 - t[3], pied - t[4]))
        x = 180
        poser(toile, jeu["fknight_idle"], 0, x, pied, tenue); x += 30
        poser(toile, jeu["fknight_run"], 0, x, pied, tenue); x += 36
        poser(toile, jeu["fknight_run"], 4, x, pied, tenue); x += 44
        poser(toile, jeu["fknight_slash"], 1, x, pied, tenue); x += 78
        poser(toile, jeu["fknight_slash"], 2, x, pied, tenue); x += 76
        poser(toile, jeu["fknight_hurt"], 1, x, pied, tenue); x += 40
        poser(toile, jeu["fknight_hurt"], 2, x, pied, tenue)
    zoom = 4
    toile = toile.resize((toile.width * zoom, toile.height * zoom), Image.NEAREST)
    toile.save(chemin)
    print(chemin, toile.size)
    # Gros plan pour juger les zones : au repos, en course (bras en arrière) et en plein coup, nu puis deux tenues.
    gros = Image.new("RGBA", (210, 3 * 46), (118, 134, 168, 255))
    for r, t in enumerate([None, 2, 4]):
        tenue = None
        if t is not None:
            noms = tenues[t]
            armure = hsv(blade(icones[noms[1]][0][0]))
            corps, cimier = casque(icones[noms[0]][0][0])
            tenue = {CASQUE: hsv(corps), CRETE: cimier, ARMURE: armure, JAMBE: armure, ECHARPE: hsv(dye(icones[noms[1]][0][0])),
                     GANT: hsv(blade(icones[noms[2]][0][0])), BOTTE: hsv(blade(icones[noms[3]][0][0])), LAME: hsv(blade(icones[noms[4]][0][0]))}
        pied = r * 46 + 43
        poser(gros, dessins["fknight_idle"], 0, 16, pied, tenue)
        poser(gros, dessins["fknight_run"], 0, 46, pied, tenue)
        poser(gros, dessins["fknight_run"], 4, 80, pied, tenue)
        poser(gros, dessins["fknight_run"], 5, 114, pied, tenue)
        poser(gros, dessins["fknight_slash2"], 2, 150, pied, tenue)
    gros = gros.resize((gros.width * 10, gros.height * 10), Image.NEAREST)
    gros.save(os.path.join(os.path.dirname(chemin), "gros_plan.png"))


def main():
    racine = sys.argv[1]
    reste = sys.argv[2:]
    sortie = ASSETS
    dessins = preparer(racine)
    autres = preparer(racine, "Colour2")
    for nom in dessins:
        grilles, _, b, tete = dessins[nom]
        zones = []
        for k, g in enumerate(grilles):
            ga = autres[nom][0][k]
            # La variante « Colour2 » a les mêmes pixels dans d'autres tons : son casque est refait aux mêmes endroits.
            tons = {}
            for y in range(HAUT):
                for x in range(LARGE):
                    if g[y][x] is not None:
                        tons.setdefault(g[y][x], ga[y][x])
            t = coiffer(nom, k, g)
            for (x, y) in t:
                ga[y][x] = tons.get(g[y][x], ga[y][x])
            z = zones_de(nom, k, g, t)
            zones.append(z)
            if t and (nom, k) not in TETES:
                haut = min(q[1] for q in t)
                droite = max(q[0] for q in t if q[1] <= haut + 5)
                for tx, ty, lettre in CIMIER:
                    x, y = droite - (6 - tx), haut + ty
                    if 0 <= x < LARGE and 0 <= y < HAUT and g[y][x] is None:
                        z[y][x] = lettre
            for y in range(HAUT):
                for x in range(LARGE):
                    table = UNI if z[y][x] == GANT else UNI_ARMURE if z[y][x] == ARMURE else {}
                    if z[y][x] == GANT and g[y][x] in CUIRS and any(
                            n == nom and k in ks and x0 <= x <= x1 and y0 <= y <= y1 for n, ks, x0, y0, x1, y1 in COUDIERES + MANCHES):
                        table = SOMBRIR
                    if g[y][x] in table:
                        g[y][x] = table[g[y][x]]
                        ga[y][x] = tons.get(g[y][x], ga[y][x])
        dessins[nom] = (grilles, zones, b, tete)
        autres[nom] = (autres[nom][0], zones, autres[nom][2], autres[nom][3])
        print(nom, tete)
    if reste and reste[0] == "texte":
        texte(dessins, reste[1:])
        return
    ecrire(dessins, sortie)
    if reste:
        controle(dessins, os.path.join(reste[0], "controle_zones.png"))
        proposition(dessins, autres, ASSETS, os.path.join(reste[0], "proposition.png"))
        revue_casques(dessins, ASSETS, os.path.join(reste[0], "revue_casques.png"))


if __name__ == "__main__":
    main()
