"""Carte des zones du chevalier de l'Aventure : quels pixels sont ses gants et ses bottes, image par image.

    python -I tools/rpg/zones_chevalier.py [planche_de_controle.png]

Lit app/src/main/assets/pixel/personnages/aventure_heros_et_monstres.txt et écrit app/src/main/assets/pixel/personnages/aventure_chevalier_zones.txt : pour chacune des
quatre animations du chevalier, un dessin `<animation>_zones` de la même taille, où `a` marque un pixel de gant et
`b` un pixel de botte (format de games/pixel/PxPack.kt). RpgArt s'en sert pour teindre gants et bottes à la couleur
des pièces portées, sans toucher à la cape, à l'épée ni à la ceinture, qui ont les mêmes couleurs dans le dessin.

Les zones sont notées à la main, image par image, dans ZONES : des rectangles (x0, y0, x1, y1), bords compris, dans
lesquels seuls les pixels de cuir et d'or comptent (les cinq couleurs de CUIR_ET_OR). Un rectangle ne doit donc
contenir, parmi ces couleurs, que le gant ou la botte : là où l'épée ou la ceinture passent tout près, la zone est
découpée rangée par rangée. Dans les rectangles de botte, les pixels noirs pris dans le pied s'y ajoutent. Avec un nom de fichier en argument, le script dessine aussi une planche de contrôle :
chaque image en grand, gants en bleu, bottes en vert.
"""
import os
import sys

RACINE = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(RACINE, "app", "src", "main", "assets", "pixel")
ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&()*+,-/:<=>?[]^_{|}"

# L'or clair et l'or sombre de l'armure, puis les trois bruns du cuir.
CUIR_ET_OR = {"ffcb68", "a96c25", "854024", "591f1c", "5b201d"}
# Le noir du dessin : dans un pied, c'est le creux de la botte (semelle, pli), pas le pantalon.
NOIR = "181220"

G, B = "a", "b"   # gant, botte

# Par animation, par image : (zone, x0, y0, x1, y1).
ZONES = {
    "knight_idle": [
        [(G, 4, 15, 7, 24), (G, 23, 19, 27, 25), (B, 10, 32, 16, 40), (B, 18, 32, 23, 40)],
        [(G, 3, 15, 7, 24), (G, 22, 19, 28, 25), (B, 10, 32, 16, 40), (B, 18, 32, 23, 40)],
        [(G, 2, 15, 6, 23), (G, 23, 18, 28, 23), (B, 10, 32, 16, 40), (B, 18, 32, 23, 40)],
        [(G, 3, 15, 7, 24), (G, 22, 19, 28, 25), (B, 10, 32, 16, 40), (B, 18, 32, 23, 40)],
    ],
    "knight_run": [
        # 0 : bras arrière, main avant ; jambe arrière repliée, jambe avant tendue.
        [(G, 20, 16, 25, 23), (G, 42, 16, 47, 22), (B, 21, 30, 29, 37), (B, 36, 31, 44, 41)],
        # 1 : le bras arrière descend jusqu'à la garde (rangée 24), la poignée commence en 25.
        [(G, 23, 18, 30, 24), (G, 40, 21, 44, 24), (B, 24, 34, 32, 38), (B, 36, 31, 40, 42)],
        # 2 : le bras passe devant le corps ; en rangée 24, les colonnes 27 à 29 sont la ceinture.
        [(G, 28, 18, 39, 23), (G, 32, 24, 38, 24), (B, 28, 29, 38, 42)],
        # 3 : la poignée de l'épée monte vers la main (rangées 21 et 22, colonnes 31 et 32) : elle reste épée.
        [(G, 31, 18, 39, 20), (G, 36, 21, 38, 21), (B, 38, 28, 41, 31), (B, 25, 33, 38, 42)],
        # 4 : la botte arrière longe l'épée : découpée rangée par rangée.
        [(G, 36, 15, 44, 18), (B, 39, 23, 44, 35),
         (B, 26, 32, 28, 32), (B, 25, 33, 29, 33), (B, 24, 34, 28, 34), (B, 23, 35, 27, 35), (B, 22, 36, 25, 36),
         (B, 22, 37, 24, 37), (B, 21, 38, 22, 38), (B, 21, 39, 22, 41), (B, 22, 42, 23, 42)],
        # 5 : en rangée 10, la colonne 39 est une ombre du visage.
        [(G, 41, 10, 44, 12), (G, 37, 13, 43, 17), (B, 16, 29, 26, 33), (B, 39, 27, 48, 33)],
        [(G, 36, 17, 44, 20), (B, 21, 30, 30, 37), (B, 36, 31, 45, 41)],
        [(G, 35, 19, 43, 22), (B, 24, 34, 32, 38), (B, 36, 31, 40, 42)],
        [(G, 30, 19, 38, 22), (B, 28, 29, 38, 42)],
        # 9 : en rangée 22, les colonnes 31 et 32 sont la poignée de l'épée.
        [(G, 27, 17, 35, 21), (G, 33, 22, 34, 22), (B, 36, 28, 41, 34), (B, 25, 33, 36, 42)],
        # 10 : comme la 4, la botte arrière longe l'épée.
        [(G, 22, 14, 30, 21), (G, 37, 18, 39, 21), (B, 39, 23, 44, 35),
         (B, 25, 32, 29, 35), (B, 22, 36, 24, 36), (B, 23, 37, 24, 37), (B, 21, 38, 21, 38), (B, 21, 39, 22, 41),
         (B, 22, 42, 23, 42)],
        [(G, 20, 13, 25, 20), (G, 42, 15, 44, 18), (B, 16, 29, 26, 32), (B, 39, 27, 48, 35)],
    ],
    "knight_slash": [
        [(G, 23, 13, 26, 22), (G, 42, 17, 46, 23), (B, 29, 30, 35, 38), (B, 37, 30, 42, 38)],
        # 1 : de dos, l'épée levée derrière la tête ; les deux mains à gauche de la ceinture.
        [(G, 25, 22, 29, 25), (B, 23, 28, 29, 38), (B, 30, 27, 41, 38)],
        # 2 : la main qui frappe au bout du bras tendu ; l'autre bras tient le fourreau.
        [(G, 52, 10, 61, 12), (G, 24, 18, 31, 21), (B, 42, 27, 48, 38), (B, 19, 31, 30, 38)],
        [(G, 49, 9, 54, 11), (G, 27, 17, 30, 21), (G, 27, 22, 29, 22), (B, 42, 27, 48, 38), (B, 19, 31, 30, 38)],
        # 4 et 5 : l'épée rengainée passe devant la botte arrière.
        [(G, 28, 18, 31, 21), (G, 29, 22, 31, 22), (B, 42, 27, 48, 38),
         (B, 26, 31, 31, 31), (B, 24, 32, 31, 32), (B, 23, 33, 31, 33), (B, 22, 34, 30, 34), (B, 21, 35, 23, 38)],
        [(G, 28, 18, 31, 21), (G, 29, 22, 31, 22), (B, 42, 27, 48, 38),
         (B, 26, 31, 31, 31), (B, 24, 32, 31, 32), (B, 23, 33, 31, 33), (B, 22, 34, 30, 34), (B, 21, 35, 23, 38)],
    ],
    "knight_hurt": [
        [(G, 10, 13, 13, 22), (G, 29, 17, 33, 23), (B, 16, 30, 22, 38), (B, 24, 30, 29, 38)],
        # 1 : accroupi, les bras croisés devant lui.
        [(G, 18, 23, 28, 29), (B, 13, 32, 19, 38), (B, 26, 30, 34, 38)],
        # 2 : renversé en arrière, un bras levé, les deux genoux en l'air.
        [(G, 15, 14, 20, 18), (G, 6, 21, 12, 24), (B, 23, 21, 28, 34), (B, 10, 27, 19, 37)],
    ],
}


def lire(chemin):
    """Les dessins d'une planche : nom -> (en-tête, palette, images), une image étant une liste de rangées de lettres."""
    lignes = open(chemin, encoding="utf-8").read().split("\n")
    dessins = {}
    i = 0
    while i < len(lignes):
        ligne = lignes[i].rstrip("\r")
        if not ligne.startswith("@"):
            i += 1
            continue
        tete = ligne[1:].split(" ")
        nombre, largeur, hauteur = int(tete[1]), int(tete[2]), int(tete[3])
        palette = [c for c in lignes[i + 1].rstrip("\r")[1:].strip().split(" ") if c]
        i += 2
        images = []
        for _ in range(nombre):
            image = []
            for _ in range(hauteur):
                rangee, suite = [], 0
                for ch in lignes[i].rstrip("\r"):
                    if ch.isdigit():
                        suite = suite * 10 + int(ch)
                        continue
                    rangee += [ch] * (suite or 1)
                    suite = 0
                rangee += ["."] * (largeur - len(rangee))
                image.append(rangee[:largeur])
                i += 1
            images.append(image)
        dessins[tete[0]] = (tete, palette, images)
    return dessins


def zones_de(nom, dessin):
    """Pour chaque image de [nom], une grille de lettres : `.` rien, `a` gant, `b` botte."""
    tete, palette, images = dessin
    couleur = {ALPHABET[k]: c for k, c in enumerate(palette)}
    assert len(ZONES[nom]) == len(images), nom
    sorties = []
    for image, rectangles in zip(images, ZONES[nom]):
        grille = [["."] * len(image[0]) for _ in image]
        for zone, x0, y0, x1, y1 in rectangles:
            touche = 0
            for y in range(y0, y1 + 1):
                for x in range(x0, x1 + 1):
                    if couleur.get(image[y][x]) in CUIR_ET_OR:
                        assert grille[y][x] in (".", zone), (nom, x, y)
                        grille[y][x] = zone
                        touche += 1
            assert touche, (nom, zone, x0, y0, x1, y1)
        # Les pixels noirs pris dans une botte en font partie : un noir d'un rectangle de botte qui touche
        # (côtés ou coins) au moins deux pixels de botte devient botte ; un second tour, plus exigeant (trois),
        # ferme les creux qui restent sans remonter dans le pantalon.
        for seuil in (2, 3):
            ajout = []
            for zone, x0, y0, x1, y1 in rectangles:
                if zone != B:
                    continue
                for y in range(y0, y1 + 1):
                    for x in range(x0, x1 + 1):
                        if grille[y][x] != "." or couleur.get(image[y][x]) != NOIR:
                            continue
                        voisins = sum(1 for dy in (-1, 0, 1) for dx in (-1, 0, 1)
                                      if 0 <= y + dy < len(grille) and 0 <= x + dx < len(grille[0]) and grille[y + dy][x + dx] == B)
                        if voisins >= seuil:
                            ajout.append((x, y))
            for x, y in ajout:
                grille[y][x] = B
        # Les bouts de pied : un noir qui touche la botte et qu'aucun autre noir ne relie au reste du corps.
        encore = True
        while encore:
            encore = False
            for zone, x0, y0, x1, y1 in rectangles:
                if zone != B:
                    continue
                for y in range(y0, y1 + 1):
                    for x in range(x0, x1 + 1):
                        if grille[y][x] != "." or couleur.get(image[y][x]) != NOIR:
                            continue
                        dedans = lambda px, py: 0 <= py < len(grille) and 0 <= px < len(grille[0])
                        touche = any(dedans(x + dx, y + dy) and grille[y + dy][x + dx] == B for dy in (-1, 0, 1) for dx in (-1, 0, 1))
                        relie = any(dedans(x + dx, y + dy) and grille[y + dy][x + dx] == "." and couleur.get(image[y + dy][x + dx]) == NOIR
                                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                        if touche and not relie:
                            grille[y][x] = B
                            encore = True
        # La semelle : dans les quatre rangées du bas d'un rectangle de botte (le pied), le noir qui touche la
        # botte par un côté la rejoint de proche en proche, sans s'éloigner de plus de deux pixels du cuir.
        cuir = [(x, y) for y, r in enumerate(grille) for x, z in enumerate(r) if z == B and couleur.get(image[y][x]) in CUIR_ET_OR]
        encore = True
        while encore:
            encore = False
            for zone, x0, y0, x1, y1 in rectangles:
                if zone != B:
                    continue
                # Le pied déborde parfois du rectangle, dessiné autour du cuir : deux pixels de marge, trois en bas.
                for y in range(max(y0, y1 - 3), min(len(grille), y1 + 4)):
                    for x in range(max(0, x0 - 2), min(len(grille[0]), x1 + 3)):
                        if grille[y][x] != "." or couleur.get(image[y][x]) != NOIR:
                            continue
                        if not any(abs(cx - x) <= 2 and abs(cy - y) <= 2 for cx, cy in cuir):
                            continue
                        if any(0 <= y + dy < len(grille) and 0 <= x + dx < len(grille[0]) and grille[y + dy][x + dx] == B
                               for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                            grille[y][x] = B
                            encore = True
        sorties.append(grille)
    return sorties


def rangee(lettres):
    """Une rangée au format PxPack : `12a` pour douze `a` de suite."""
    out, i = "", 0
    while i < len(lettres):
        j = i
        while j < len(lettres) and lettres[j] == lettres[i]:
            j += 1
        out += (str(j - i) if j - i > 1 else "") + lettres[i]
        i = j
    return out


def planche(dessins, zones, chemin):
    from PIL import Image
    zoom = 8
    teinte = {"a": (60, 150, 255), "b": (60, 220, 110)}
    lignes = []
    for nom in ZONES:
        tete, palette, images = dessins[nom]
        couleur = {ALPHABET[k]: tuple(int(c[j:j + 2], 16) for j in (0, 2, 4)) for k, c in enumerate(palette)}
        largeur, hauteur = len(images[0][0]), len(images[0])
        im = Image.new("RGB", (len(images) * (largeur + 2), hauteur + 2), (118, 134, 168))
        for k, image in enumerate(images):
            for y in range(hauteur):
                for x in range(largeur):
                    if image[y][x] == ".":
                        continue
                    c = couleur[image[y][x]]
                    z = zones[nom][k][y][x]
                    if z != ".":
                        # La zone garde l'ombre du dessin : on reconnaît encore la forme.
                        v = max(c) / 255
                        c = tuple(int(t * (.35 + .65 * v)) for t in teinte[z])
                    im.putpixel((k * (largeur + 2) + 1 + x, 1 + y), c)
        lignes.append(im.resize((im.width * zoom, im.height * zoom), Image.NEAREST))
    total = Image.new("RGB", (max(l.width for l in lignes), sum(l.height for l in lignes)), (118, 134, 168))
    y = 0
    for l in lignes:
        total.paste(l, (0, y))
        y += l.height
    total.save(chemin)
    print(chemin)


def main():
    dessins = lire(os.path.join(ASSETS, "personnages/aventure_heros_et_monstres.txt"))
    zones = {nom: zones_de(nom, dessins[nom]) for nom in ZONES}
    out = ["; Les gants (a) et les bottes (b) du chevalier, image par image : fabriqué par tools/rpg/zones_chevalier.py.",
           "; Ne pas retoucher à la main : corriger la table ZONES du script et le relancer.", ""]
    for nom in ZONES:
        tete = dessins[nom][0]
        out.append("@" + nom + "_zones " + " ".join(tete[1:]))
        out.append("~000001 000002")
        for grille in zones[nom]:
            out += [rangee(r) for r in grille]
        out.append("")
        gants = sum(r.count("a") for g in zones[nom] for r in g)
        bottes = sum(r.count("b") for g in zones[nom] for r in g)
        print(f"{nom} : {len(zones[nom])} images, {gants} pixels de gant, {bottes} de botte")
    with open(os.path.join(ASSETS, "personnages/aventure_chevalier_zones.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(out))
    if len(sys.argv) > 1:
        planche(dessins, zones, sys.argv[1])


if __name__ == "__main__":
    main()
