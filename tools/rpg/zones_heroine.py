"""Carte des zones de l'héroïne de l'Aventure : quels pixels sont ses cheveux, sa tunique, ses gants, ses bottes
et la traînée de son coup d'épée, image par image.

    python -I tools/rpg/zones_heroine.py [planche_de_controle.png]

Lit `sword_idle`, `sword_run`, `sword_act` dans app/src/main/assets/pixel/personnages/aventure_heros_et_monstres.txt et `sword_hurt` dans
personnages/heroine.txt, et écrit app/src/main/assets/pixel/personnages/heroine_zones.txt : pour chaque animation, un dessin
`<animation>_zones` de la même taille (format de games/pixel/PxPack.kt) où chaque lettre marque une zone :

    a  cheveux   (ils prennent la couleur du casque porté : elle n'en porte pas sur la tête)
    b  tunique   (la couleur de l'armure)
    c  gants
    d  bottes
    e  traînée du coup d'épée (la couleur de l'arme : son épée ne se voit pas)
    f  corps     (manches et pantalon sombres : la couleur la plus présente de l'armure, en sombre)

RpgArt s'en sert pour teindre chaque zone à la couleur de la pièce portée. Le reste (peau, ceinture, col de
fourrure, yeux) ne change jamais.

Les zones sont trouvées par les couleurs et la forme, pas notées à la main :
  - cheveux : tout le blond (tête, longue tresse), sauf la ceinture : une barre blonde large posée contre la tunique ;
  - tunique : les deux rouges, sauf un pixel rouge isolé (son œil) ;
  - corps : le noir et le violet sombre des manches et du pantalon, sauf dans le visage (le noir qui touche la
    peau du visage ou l'œil, ce sont ses yeux et l'ombre de sa frange) ;
  - le gris et le crème habillent le col de fourrure, les gants et les bottes : une tache qui touche les cheveux et
    la tunique est le col (il ne change pas) ; une tache qui touche le pantalon ou le sol est une botte ; le reste,
    au bout des manches, un gant, avec le sombre pris dedans (entre les doigts, le creux du poing).
CORRECTIONS force une zone là où cette règle se trompe : par animation et par image, des rectangles
(zone ou "." pour retirer, x0, y0, x1, y1), bords compris. Avec un nom de fichier en argument, le script dessine une
planche de contrôle : chaque image en grand, et la même avec ses zones en couleurs franches.

Le cou et le menton : le pack les dessine dans le brun le plus sombre des cheveux, juste sous un visage de trois
pixels de large ; teints comme la chevelure, ils lui faisaient une barbe (21/11/2026). Ils sont repeints en peau
(`cou_de`) : la rangée juste sous la peau du visage devient le menton, le reste du cou et le bord du visage qui ne
touche aucun cheveu une ombre de peau. Ces pixels sortent dans `<animation>_plus`, comme la tresse, hors de toute zone.
"""
import os
import sys

RACINE = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(RACINE, "app", "src", "main", "assets", "pixel")
ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&()*+,-/:<=>?[]^_{|}"

BLOND = {"ffcc61", "bc6c17", "983e1d"}
ROUGE = {"ed053e", "810936"}
GRIS = {"8a7a71", "8a7970", "4e423d", "4d413c"}
CREME = "ffd9b9"
PANTALON = "573b60"
TRAINEE = {"ffffff", "2b92c9"}
SOMBRE = {"130a1b", "573b60", "3c2d32"}
VISAGE = "e1924d"
CHEVEUX, TUNIQUE, GANT, BOTTE, COUP, CORPS = "a", "b", "c", "d", "e", "f"

ANIMATIONS = [("sword_idle", "personnages/aventure_heros_et_monstres.txt"), ("sword_run", "personnages/aventure_heros_et_monstres.txt"), ("sword_act", "personnages/aventure_heros_et_monstres.txt"),
              ("sword_hurt", "personnages/heroine.txt")]

# Par animation, par numéro d'image : (zone ou ".", x0, y0, x1, y1). Appliquées après la règle, dans l'ordre.
CORRECTIONS = {
    "sword_run": {
        # 0 : la jambe arrière, levée à l'horizontale, ne touche ni le sol ni assez le pantalon.
        0: [(BOTTE, 3, 23, 15, 29)],
        # 2 : le bras qui part en arrière frôle le pantalon ; la jambe avant est en l'air.
        2: [(GANT, 8, 12, 11, 17), (BOTTE, 17, 23, 22, 31)],
        3: [(BOTTE, 0, 20, 10, 26)],
        5: [(BOTTE, 17, 20, 24, 31)],
    },
    "sword_hurt": {
        # 1 : l'avant-bras levé devant le visage touche les cheveux et la tunique, comme le col.
        1: [(GANT, 12, 6, 14, 9)],
        # 2 : le bras tendu jusqu'au sol, poing appuyé par terre.
        2: [(GANT, 21, 28, 26, 40)],
    },
}

# La tresse dessinée en plus, là où le pack la laisse flotter loin de la tête pendant la course : par animation et
# par image, les points d'un trait (x, y) du haut vers le bas, pointés par le propriétaire sur la planche de contrôle
# (21/11/2026). Le script relie chaque point au plus proche des suivants ; ces pixels deviennent des cheveux, même
# par-dessus le col. Ils sortent dans un dessin `<animation>_plus` que RpgArt pose sur l'image.
TRESSE = {
    "sword_run": {
        0: [(20, 6), (19, 6), (18, 6), (18, 7), (17, 7), (18, 8), (17, 8), (16, 8), (17, 9), (15, 9), (17, 10), (16, 10), (15, 10),
            (14, 10), (15, 11), (13, 11), (14, 12), (13, 12), (12, 12)],
        1: [(17, 7), (17, 8), (16, 8), (15, 8), (15, 9), (14, 9), (14, 11), (13, 11), (12, 11), (11, 11), (13, 12), (11, 12),
            (12, 13), (11, 14), (13, 15), (12, 15), (11, 15), (11, 16), (9, 16), (10, 17), (11, 18), (11, 19), (10, 19), (8, 20), (7, 22)],
        3: [(17, 4), (16, 5), (17, 5), (18, 5), (19, 5), (17, 6), (18, 6), (19, 6)],
        4: [(19, 6), (19, 7), (18, 7), (18, 8), (17, 8), (16, 8), (16, 9), (15, 9), (14, 9), (13, 9), (11, 9), (15, 10), (14, 10),
            (13, 10), (12, 10), (14, 11), (14, 12), (13, 12)],
    },
}
# Les pixels blonds qui sont la ceinture et que la règle prend pour des cheveux (course : la ceinture y est courte et
# de travers), pointés de la même façon.
CEINTURE = {
    "sword_run": {
        0: [(13, 17), (14, 17), (15, 18), (16, 19), (17, 19)],
        1: [(13, 17), (14, 17), (17, 18), (18, 18), (19, 18)],
        3: [(11, 17), (12, 17), (14, 18), (15, 18), (16, 18)],
        6: [(12, 17), (14, 16), (14, 17), (15, 17)],
    },
}
TON_TRESSE, OMBRE_TRESSE, CLAIR_TRESSE = "bc6c17", "983e1d", "ffcc61"
OMBRE_PEAU = "a85530"

VOISINS8 = [(dx, dy) for dx in (-1, 0, 1) for dy in (-1, 0, 1) if dx or dy]


def trait(points):
    """Les cases d'un trait continu qui passe par tous les points, chacun relié au plus proche de ceux qui restent."""
    reste = list(points)
    ici = reste.pop(0)
    cases = {ici}
    while reste:
        suivant = min(reste, key=lambda p: (p[0] - ici[0]) ** 2 + (p[1] - ici[1]) ** 2)
        reste.remove(suivant)
        (x0, y0), (x1, y1) = ici, suivant
        pas = max(abs(x1 - x0), abs(y1 - y0))
        for i in range(pas + 1):
            cases.add((round(x0 + (x1 - x0) * i / max(pas, 1)), round(y0 + (y1 - y0) * i / max(pas, 1))))
        ici = suivant
    return cases
VOISINS4 = [(1, 0), (-1, 0), (0, 1), (0, -1)]


def lire(chemin):
    """Les dessins d'un fichier : nom -> (en-tête, palette, images), une image étant une grille de couleurs hexa ou None."""
    lignes = open(chemin, encoding="utf-8").read().split("\n")
    dessins = {}
    i = 0
    while i < len(lignes):
        ligne = lignes[i].rstrip("\r")
        if not ligne.startswith("@"):
            i += 1
            continue
        tete = ligne[1:].split(" ")
        nombre, large, haut = int(tete[1]), int(tete[2]), int(tete[3])
        palette = [c for c in lignes[i + 1].rstrip("\r")[1:].strip().split(" ") if c]
        i += 2
        images = []
        for _ in range(nombre):
            grille = []
            for _ in range(haut):
                rang = []
                compte = 0
                for ch in lignes[i].rstrip("\r"):
                    if ch.isdigit():
                        compte = compte * 10 + int(ch)
                        continue
                    n = compte or 1
                    compte = 0
                    rang.extend([None if ch == "." else palette[ALPHABET.index(ch)]] * n)
                rang = (rang + [None] * large)[:large]
                grille.append(rang)
                i += 1
            images.append(grille)
        dessins[tete[0]] = (tete, palette, images)
    return dessins


def taches(grille, dedans, voisins=VOISINS8):
    """Les taches de pixels pour lesquels dedans(couleur) est vrai."""
    haut, large = len(grille), len(grille[0])
    vus = set()
    out = []
    for y in range(haut):
        for x in range(large):
            if (x, y) in vus or not dedans(grille[y][x]):
                continue
            tache = {(x, y)}
            pile = [(x, y)]
            while pile:
                a, b = pile.pop()
                for dx, dy in voisins:
                    q = (a + dx, b + dy)
                    if 0 <= q[0] < large and 0 <= q[1] < haut and q not in tache and dedans(grille[q[1]][q[0]]):
                        tache.add(q)
                        pile.append(q)
            vus |= tache
            out.append(tache)
    return out


def touche(a, b):
    """Vrai si deux taches ont des pixels voisins (coins compris)."""
    return any((x + dx, y + dy) in b for (x, y) in a for dx, dy in VOISINS8)


def zones_de(nom, numero, grille):
    haut, large = len(grille), len(grille[0])
    zone = [[None] * large for _ in range(haut)]
    def couleur(x, y):
        return grille[y][x] if 0 <= x < large and 0 <= y < haut else None

    # La ceinture a les couleurs des cheveux : c'est une barre d'au moins quatre pixels blonds de large, posée contre
    # la tunique (du rouge juste au-dessus ou juste au-dessous). Tout le reste du blond est chevelure : la tête, la
    # longue tresse qui pend le long du corps ou vole derrière elle.
    ceinture = set()
    for y in range(haut):
        x = 0
        while x < large:
            if grille[y][x] not in BLOND:
                x += 1
                continue
            fin = x
            while fin < large and grille[y][fin] in BLOND:
                fin += 1
            contre = sum(1 for k in range(x, fin) if couleur(k, y - 1) in ROUGE or couleur(k, y + 1) in ROUGE
                         or couleur(k, y - 2) in ROUGE or couleur(k, y + 2) in ROUGE)
            if fin - x >= 4 and contre >= 2:
                ceinture |= {(k, y) for k in range(x, fin)}
            x = fin
    blondes = taches(grille, lambda c: c in BLOND)
    tete = min(blondes, key=lambda t: min(p[1] for p in t)) if blondes else set()
    # La ceinture ne monte jamais dans la tête : une barre blonde dans les dix rangées du haut des cheveux est une mèche.
    haut_tete = min((p[1] for p in tete), default=0)
    ceinture = {p for p in ceinture if p[1] > haut_tete + 10}
    cheveux = {p for t in blondes for p in t} - ceinture
    for (x, y) in cheveux:
        zone[y][x] = CHEVEUX
    # La tunique : les rouges, sauf un pixel isolé (l'œil).
    yeux = set()
    for t in taches(grille, lambda c: c in ROUGE, VOISINS4):
        if len(t) >= 2:
            for (x, y) in t:
                zone[y][x] = TUNIQUE
        else:
            yeux |= t
    # Le corps : tout le sombre, sauf ce qui touche la peau du visage ou l'œil (ses yeux, l'ombre sous sa frange).
    for y in range(haut):
        for x in range(large):
            if grille[y][x] not in SOMBRE:
                continue
            if any(couleur(x + dx, y + dy) == VISAGE or (x + dx, y + dy) in yeux for dx, dy in VOISINS8):
                continue
            zone[y][x] = CORPS
    pieds = max((y for y in range(haut) for x in range(large) if grille[y][x] is not None), default=haut - 1)
    # Le gris et le crème qui l'éclaire habillent trois choses : le col de fourrure, les gants, les bottes.
    # Le col est posé sur les épaules : il touche à la fois les cheveux et la tunique. Une botte touche le pantalon
    # (violet sombre) ou descend jusqu'au sol. Le reste, au bout des manches, ce sont les gants.
    for t in taches(grille, lambda c: c in GRIS or c == CREME):
        autour = [couleur(x + dx, y + dy) for (x, y) in t for dx, dy in VOISINS8 if (x + dx, y + dy) not in t]
        pantalon = sum(1 for c in autour if c == PANTALON)
        au_sol = max(p[1] for p in t) >= pieds - 1
        col = any(c in BLOND for c in autour) and any(c in ROUGE for c in autour) and min(p[1] for p in t) <= haut_tete + 12
        if au_sol or pantalon >= 2 and not col:
            z = BOTTE
        elif col:
            continue
        else:
            z = GANT
        for (x, y) in t:
            zone[y][x] = z
    # Toute la main : le sombre pris dans un gant (entre les doigts, le creux du poing, le bord du poignet) en fait
    # partie. Un pixel sombre entouré d'au moins trois pixels de gant devient gant, en deux passes pour le cœur du poing.
    for _ in range(2):
        pris = [(x, y) for y in range(haut) for x in range(large)
                if grille[y][x] in SOMBRE and zone[y][x] != GANT
                and sum(1 for dx, dy in VOISINS8 if 0 <= x + dx < large and 0 <= y + dy < haut and zone[y + dy][x + dx] == GANT) >= 3]
        for (x, y) in pris:
            zone[y][x] = GANT
    for y in range(haut):
        for x in range(large):
            if grille[y][x] in TRAINEE:
                zone[y][x] = COUP
    # La ceinture pointée à la main : ces pixels blonds, et les blonds qui les touchent par un côté, ne sont pas des cheveux.
    for (x, y) in CEINTURE.get(nom, {}).get(numero, []):
        for (a, b) in [(x, y)] + [(x + dx, y + dy) for dx, dy in VOISINS4]:
            if couleur(a, b) in BLOND and zone[b][a] == CHEVEUX and abs(b - y) + abs(a - x) <= 1 and b >= y - 0:
                zone[b][a] = None
    # La tresse ajoutée : des cheveux, quoi qu'il y ait dessous.
    for (x, y) in tresse_de(nom, numero, grille):
        zone[y][x] = CHEVEUX
    # Le cou et le menton repeints en peau : plus des cheveux.
    for (x, y) in cou_de(grille):
        zone[y][x] = None
    for (z, x0, y0, x1, y1) in CORRECTIONS.get(nom, {}).get(numero, []):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                # Une correction de gant ou de botte ne prend que le gris et le crème : le rectangle peut être large.
                if grille[y][x] is not None and (z not in (GANT, BOTTE) or grille[y][x] in GRIS or grille[y][x] == CREME):
                    zone[y][x] = None if z == "." else z
    return zone


def cou_de(grille):
    """Le cou et le menton à repeindre en peau : {(x, y): couleur}. Ce sont les pixels du brun le plus sombre des
    cheveux posés sous la peau du visage (colonne par colonne, tant que ce brun continue) et ceux qui bordent la peau,
    plus bas que son haut, sans toucher aucun autre cheveu (le contour de la mâchoire, devant elle quand elle court).
    Juste sous la peau : le menton, en peau ; le reste : une ombre de peau."""
    haut, large = len(grille), len(grille[0])
    blonds = [y for y in range(haut) for x in range(large) if grille[y][x] in BLOND]
    if not blonds:
        return {}
    y0 = min(blonds)
    # La peau du visage : dans la tête seulement (les mains nues plus bas ont la même couleur).
    peau = {(x, y) for y in range(haut) for x in range(large) if grille[y][x] == VISAGE and y < y0 + 16}
    if not peau:
        return {}
    dessus = min(p[1] for p in peau)
    sous = {}
    for x in {p[0] for p in peau}:
        y = max(p[1] for p in peau if p[0] == x) + 1
        premier = True
        while y < haut and grille[y][x] == OMBRE_TRESSE:
            sous[(x, y)] = VISAGE if premier else OMBRE_PEAU
            premier = False
            y += 1
    bord = {}
    for (x, y) in peau:
        for dx, dy in VOISINS4:
            a, b = x + dx, y + dy
            if not (0 <= a < large and 0 <= b < haut) or b <= dessus or grille[b][a] != OMBRE_TRESSE or (a, b) in sous:
                continue
            if any(0 <= a + ex < large and 0 <= b + ey < haut and grille[b + ey][a + ex] in (TON_TRESSE, CLAIR_TRESSE) for ex, ey in VOISINS4):
                continue
            bord[(a, b)] = OMBRE_PEAU
    return {**bord, **sous}


def tresse_de(nom, numero, grille):
    """Les cases de tresse à dessiner sur cette image (celles qui ne sont pas déjà blondes), dans le cadre."""
    points = TRESSE.get(nom, {}).get(numero)
    if not points:
        return set()
    haut, large = len(grille), len(grille[0])
    cases = {(x, y) for (x, y) in trait(points) if 0 <= x < large and 0 <= y < haut and grille[y][x] not in BLOND}
    # Une chevelure pleine, pas un trait : autour du tracé, toute case vide prise entre deux cheveux (à gauche et à
    # droite, au-dessus et au-dessous, ou en diagonale) est bouchée, en trois passes.
    x0 = min(p[0] for p in cases) - 3; x1 = max(p[0] for p in cases) + 3
    y0 = min(p[1] for p in cases) - 3; y1 = max(p[1] for p in cases) + 3

    def cheveu(x, y):
        return (x, y) in cases or (0 <= x < large and 0 <= y < haut and grille[y][x] in BLOND)

    def plein(x, y):
        return (x, y) in cases or (0 <= x < large and 0 <= y < haut and grille[y][x] is not None)

    for _ in range(3):
        trous = set()
        for y in range(max(0, y0), min(haut, y1 + 1)):
            for x in range(max(0, x0), min(large, x1 + 1)):
                if grille[y][x] is not None or (x, y) in cases:
                    continue
                if (cheveu(x - 1, y) and cheveu(x + 1, y)) or (cheveu(x, y - 1) and cheveu(x, y + 1))                         or (cheveu(x - 1, y - 1) and cheveu(x + 1, y + 1)) or (cheveu(x + 1, y - 1) and cheveu(x - 1, y + 1)):
                    trous.add((x, y))
                # Le fond qui se voit dans son dos, entre la chevelure et le corps : bouché lui aussi.
                elif (cheveu(x - 1, y) and plein(x + 1, y)) or (plein(x - 1, y) and cheveu(x + 1, y))                         or (cheveu(x, y - 1) and plein(x, y + 1)) or (plein(x, y - 1) and cheveu(x, y + 1)):
                    trous.add((x, y))
        if not trous:
            break
        cases |= trous
    return cases


def rangee(lettres):
    """Une rangée au format compressé de PxPack."""
    out = []
    i = 0
    while i < len(lettres):
        j = i
        while j < len(lettres) and lettres[j] == lettres[i]:
            j += 1
        out.append((str(j - i) if j - i > 1 else "") + lettres[i])
        i = j
    return "".join(out)


def main():
    sources = {}
    cartes = {}
    sortie = ["; Les zones de l'héroïne, image par image : a cheveux, b tunique, c gants, d bottes, e traînée du coup d'épée, f corps sombre.",
              "; Fabriqué par tools/rpg/zones_heroine.py. Ne pas retoucher à la main : corriger CORRECTIONS dans le script et le relancer.", ""]
    for nom, fichier in ANIMATIONS:
        if fichier not in sources:
            sources[fichier] = lire(os.path.join(ASSETS, fichier))
        tete, _, images = sources[fichier][nom]
        cartes[nom] = (images, [zones_de(nom, k, g) for k, g in enumerate(images)])
        sortie.append("@" + nom + "_zones " + " ".join(tete[1:]))
        sortie.append("~000001 000002 000003 000004 000005 000006")
        for carte in cartes[nom][1]:
            for rang in carte:
                sortie.append(rangee([z or "." for z in rang]))
        sortie.append("")
        # Le dessin des pixels ajoutés : la tresse, dans le dégradé de sa chevelure (clair sur le dessus, rien de blond
        # au-dessus ; sombre dessous, rien de blond en dessous ; le ton moyen entre les deux), puis le cou en peau.
        lettre_cou = {VISAGE: "d", OMBRE_PEAU: "e"}
        sortie.append("@" + nom + "_plus " + " ".join(tete[1:]))
        sortie.append("~" + " ".join([TON_TRESSE, OMBRE_TRESSE, CLAIR_TRESSE, VISAGE, OMBRE_PEAU]))
        for k, grille in enumerate(images):
            cases = tresse_de(nom, k, grille)
            cou = cou_de(grille)

            def cheveu(x, y, grille=grille, cases=cases):
                return (x, y) in cases or (0 <= y < len(grille) and 0 <= x < len(grille[0]) and grille[y][x] in BLOND)

            for y, rang in enumerate(grille):
                sortie.append(rangee([lettre_cou[cou[(x, y)]] if (x, y) in cou else "." if (x, y) not in cases else
                                      ("c" if not cheveu(x, y - 1) else "b" if not cheveu(x, y + 1) else "a")
                                      for x in range(len(rang))]))
        sortie.append("")
        # La planche de contrôle montre le cou repeint.
        cartes[nom] = ([[[cou_de(g).get((x, y), c) for x, c in enumerate(rang)] for y, rang in enumerate(g)] for g in images],
                       cartes[nom][1])
    with open(os.path.join(ASSETS, "personnages/heroine_zones.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(sortie))
    print("personnages/heroine_zones.txt :", ", ".join(n + " (" + str(len(c[0])) + ")" for n, c in cartes.items()))
    if len(sys.argv) > 1:
        planche(cartes, sys.argv[1])


def planche(cartes, chemin):
    from PIL import Image
    teintes = {CHEVEUX: (255, 0, 255), TUNIQUE: (0, 230, 255), GANT: (40, 90, 255), BOTTE: (40, 220, 60), COUP: (255, 235, 0), CORPS: (255, 130, 20)}
    zoom = 6
    bandes = []
    for nom, (images, zones) in cartes.items():
        haut, large = len(images[0]), len(images[0][0])
        bande = Image.new("RGB", (len(images) * (large + 2) * zoom, (2 * haut + 3) * zoom), (118, 134, 168))
        for k, (grille, zone) in enumerate(zip(images, zones)):
            for y in range(haut):
                for x in range(large):
                    c = grille[y][x]
                    if zone[y][x] == CHEVEUX and c not in BLOND:
                        dessus = y > 0 and (zone[y - 1][x] == CHEVEUX)
                        dessous = y + 1 < haut and (zone[y + 1][x] == CHEVEUX)
                        c = CLAIR_TRESSE if not dessus else OMBRE_TRESSE if not dessous else TON_TRESSE
                    if c is None:
                        continue
                    rgb = tuple(int(c[j:j + 2], 16) for j in (0, 2, 4))
                    marque = teintes.get(zone[y][x], tuple(v // 3 + 40 for v in rgb))
                    for (dessus, couleur) in ((0, rgb), (haut + 2, marque)):
                        x0 = (k * (large + 2) + 1 + x) * zoom
                        y0 = (dessus + 1 + y) * zoom
                        bande.paste(couleur, (x0, y0, x0 + zoom, y0 + zoom))
        bandes.append(bande)
    total = Image.new("RGB", (max(b.width for b in bandes), sum(b.height for b in bandes)), (118, 134, 168))
    y = 0
    for b in bandes:
        total.paste(b, (0, y))
        y += b.height
    total.save(chemin)
    print(chemin)


if __name__ == "__main__":
    main()
