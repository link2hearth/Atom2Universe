"""Carte des zones de l'héroïne de l'Aventure : quels pixels sont ses cheveux, sa tunique, ses gants, ses bottes
et la traînée de son coup d'épée, image par image.

    python -I tools/rpg/zones_heroine.py [planche_de_controle.png]

Lit `sword_idle`, `sword_run`, `sword_act` dans app/src/main/assets/rpg/pack_sprites.txt et `sword_hurt` dans
pack_heroine.txt, et écrit app/src/main/assets/rpg/pack_zones_heroine.txt : pour chaque animation, un dessin
`<animation>_zones` de la même taille (format de games/pixel/PxPack.kt) où chaque lettre marque une zone :

    a  cheveux   (ils prennent la couleur du casque porté : elle n'en porte pas sur la tête)
    b  tunique   (la couleur de l'armure)
    c  gants
    d  bottes
    e  traînée du coup d'épée (la couleur de l'arme : son épée ne se voit pas)

RpgArt s'en sert pour teindre chaque zone à la couleur de la pièce portée. Le reste (peau, ceinture, col de
fourrure, vêtements sombres) ne change jamais.

Les zones sont trouvées par les couleurs et la forme, pas notées à la main :
  - cheveux : tout le blond (tête, longue tresse), sauf la ceinture : une barre blonde large posée contre la tunique ;
  - tunique : les deux rouges, sauf un pixel rouge isolé (son œil) ;
  - le gris et le crème habillent le col de fourrure, les gants et les bottes : une tache qui touche les cheveux et
    la tunique est le col (il ne change pas) ; une tache qui touche le pantalon ou le sol est une botte ; le reste,
    au bout des manches, un gant.
CORRECTIONS force une zone là où cette règle se trompe : par animation et par image, des rectangles
(zone ou "." pour retirer, x0, y0, x1, y1), bords compris. Avec un nom de fichier en argument, le script dessine une
planche de contrôle : chaque image en grand, et la même avec ses zones en couleurs franches.
"""
import os
import sys

RACINE = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(RACINE, "app", "src", "main", "assets", "rpg")
ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&()*+,-/:<=>?[]^_{|}"

BLOND = {"ffcc61", "bc6c17", "983e1d"}
ROUGE = {"ed053e", "810936"}
GRIS = {"8a7a71", "8a7970", "4e423d", "4d413c"}
CREME = "ffd9b9"
PANTALON = "573b60"
TRAINEE = {"ffffff", "2b92c9"}
CHEVEUX, TUNIQUE, GANT, BOTTE, COUP = "a", "b", "c", "d", "e"

ANIMATIONS = [("sword_idle", "pack_sprites.txt"), ("sword_run", "pack_sprites.txt"), ("sword_act", "pack_sprites.txt"),
              ("sword_hurt", "pack_heroine.txt")]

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

VOISINS8 = [(dx, dy) for dx in (-1, 0, 1) for dy in (-1, 0, 1) if dx or dy]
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
    for t in taches(grille, lambda c: c in ROUGE, VOISINS4):
        if len(t) >= 2:
            for (x, y) in t:
                zone[y][x] = TUNIQUE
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
    for y in range(haut):
        for x in range(large):
            if grille[y][x] in TRAINEE:
                zone[y][x] = COUP
    for (z, x0, y0, x1, y1) in CORRECTIONS.get(nom, {}).get(numero, []):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                # Une correction de gant ou de botte ne prend que le gris et le crème : le rectangle peut être large.
                if grille[y][x] is not None and (z not in (GANT, BOTTE) or grille[y][x] in GRIS or grille[y][x] == CREME):
                    zone[y][x] = None if z == "." else z
    return zone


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
    sortie = ["; Les zones de l'héroïne, image par image : a cheveux, b tunique, c gants, d bottes, e traînée du coup d'épée.",
              "; Fabriqué par tools/rpg/zones_heroine.py. Ne pas retoucher à la main : corriger CORRECTIONS dans le script et le relancer.", ""]
    for nom, fichier in ANIMATIONS:
        if fichier not in sources:
            sources[fichier] = lire(os.path.join(ASSETS, fichier))
        tete, _, images = sources[fichier][nom]
        cartes[nom] = (images, [zones_de(nom, k, g) for k, g in enumerate(images)])
        sortie.append("@" + nom + "_zones " + " ".join(tete[1:]))
        sortie.append("~000001 000002 000003 000004 000005")
        for carte in cartes[nom][1]:
            for rang in carte:
                sortie.append(rangee([z or "." for z in rang]))
        sortie.append("")
    with open(os.path.join(ASSETS, "pack_zones_heroine.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(sortie))
    print("pack_zones_heroine.txt :", ", ".join(n + " (" + str(len(c[0])) + ")" for n, c in cartes.items()))
    if len(sys.argv) > 1:
        planche(cartes, sys.argv[1])


def planche(cartes, chemin):
    from PIL import Image
    teintes = {CHEVEUX: (255, 0, 255), TUNIQUE: (0, 230, 255), GANT: (40, 90, 255), BOTTE: (40, 220, 60), COUP: (255, 235, 0)}
    zoom = 6
    bandes = []
    for nom, (images, zones) in cartes.items():
        haut, large = len(images[0]), len(images[0][0])
        bande = Image.new("RGB", (len(images) * (large + 2) * zoom, (2 * haut + 3) * zoom), (118, 134, 168))
        for k, (grille, zone) in enumerate(zip(images, zones)):
            for y in range(haut):
                for x in range(large):
                    c = grille[y][x]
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
