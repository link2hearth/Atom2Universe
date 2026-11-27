"""Les nouveaux habits de héros de l'Aventure (tri du 27/11/2026) : leurs animations, leurs cartes de zones, des planches.

    python -I tools/rpg/convertir_nouveaux_heros.py <clé|tous> "<dossier Téléchargements>" [dossier des planches] [--pilote]

Clés : bandit, hero_knight, knight_player, knight_pack (voir HEROS). Les packs sont lus directement dans leurs zips
(`<Téléchargements>\\Pixels\\Bandits.zip`…). Même modèle que Shaia (tools/rpg/convertir_shaia.py) : les dessins restent
tels quels, le jeu les pose sur une couche plus fine que la bande (RpgArt.ZonedHero.grain), jamais réduits.
Écrit dans app/src/main/assets/pixel/personnages, au format de games/pixel/PxPack.kt :
  <fichier>.txt        les animations, dans les couleurs du pack ;
  <fichier>_zones.txt  pour chaque animation un dessin `<animation>_zones` où chaque lettre marque une zone :
        a  casque     (les cheveux, la capuche ou le heaume : couleur du casque porté)
        b  armure     (cuirasse, tunique, épaulières : couleur de l'armure)
        c  gants      (brassards, gantelets)
        d  bottes
        e  bouclier
        f  arme       (lame, garde, poignée)
        g  effet      (traînées et éclairs peints dans le pack : teinte de l'arme, leur lumière gardée)
        h  étoffe     (écharpe, cape, jupe, tabard : l'étoffe de l'armure, RpgArt.dye)
  La peau, les yeux et les traits noirs n'ont pas de zone : ils ne changent jamais.

Les zones sont trouvées par la couleur et la place (près du visage, des mains, du bas du corps, d'un seul tenant…) ;
CORRECTIONS force une zone là où la règle se trompe. Les coups commencent par leur première image en double (la bande
saute l'image 0 d'un coup). Le point des pieds vient de la première image de repos.
"""
import colorsys
import math
import io
import os
import sys
import zipfile
from collections import deque

from PIL import Image, ImageDraw

ICI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(ICI), "pixel"))
import pxpack  # noqa: E402

ASSETS = os.path.join(os.path.dirname(os.path.dirname(ICI)), "app", "src", "main", "assets", "pixel")
CASQUE, ARMURE, GANTS, BOTTES, BOUCLIER, ARME, EFFET, ETOFFE = "abcdefgh"
ZONES = (CASQUE, ARMURE, GANTS, BOTTES, BOUCLIER, ARME, EFFET, ETOFFE)
V4 = ((1, 0), (-1, 0), (0, 1), (0, -1))
V8 = V4 + ((1, 1), (1, -1), (-1, 1), (-1, -1))


# ---------------------------------------------------------------------------------------------------------------------
# Lecture des packs


class Zip:
    def __init__(self, chemin):
        self.z = zipfile.ZipFile(chemin)
        self.noms = {n.replace("\\", "/"): n for n in self.z.namelist()}
        self.cache = {}

    def image(self, nom):
        if nom not in self.cache:
            vrai = self.noms.get(nom) or next(v for k, v in self.noms.items() if k.endswith("/" + nom) or k == nom)
            self.cache[nom] = Image.open(io.BytesIO(self.z.read(vrai))).convert("RGBA")
        return self.cache[nom]


def dossier(motif, images):
    """Des images séparées : motif avec {k}, pour chaque numéro de [images]."""
    return [("file", motif.format(k=k)) for k in images]


def bande(fichier, largeur, images):
    """Des images prises dans une bande horizontale de [largeur] pixels par image."""
    return [("strip", fichier, largeur, k) for k in images]


def coup(images):
    return images[:1] + images


def charger(z, spec):
    if spec[0] == "file":
        im = z.image(spec[1])
    else:
        _, f, w, k = spec
        s = z.image(f)
        im = s.crop((k * w, 0, k * w + w, s.height))
    return im


def grille(im):
    w, h = im.size
    px = im.load()
    return [["%02x%02x%02x" % px[x, y][:3] if px[x, y][3] >= 128 else None for x in range(w)] for y in range(h)]


# ---------------------------------------------------------------------------------------------------------------------
# Outils de forme


def taches(g, dedans, voisins=V8):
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


def distance(g, sources):
    """Pour chaque case, le nombre de pas (en diagonale aussi) jusqu'à la plus proche des [sources] ; 999 sans source."""
    h, w = len(g), len(g[0])
    d = [[999] * w for _ in range(h)]
    q = deque()
    for x, y in sources:
        d[y][x] = 0
        q.append((x, y))
    while q:
        x, y = q.popleft()
        for dx, dy in V8:
            nx, ny = x + dx, y + dy
            if 0 <= nx < w and 0 <= ny < h and d[ny][nx] > d[y][x] + 1:
                d[ny][nx] = d[y][x] + 1
                q.append((nx, ny))
    return d


def ou(g, couleurs):
    return [(x, y) for y in range(len(g)) for x in range(len(g[0])) if g[y][x] in couleurs]


def boite(points):
    xs = [p[0] for p in points]; ys = [p[1] for p in points]
    return min(xs), min(ys), max(xs), max(ys)


def epais(t, n=3):
    dans = set(t)
    return any(all((x + dx, y + dy) in dans for dy in range(n) for dx in range(n)) for x, y in t)


def droit(t, ecart=1.3):
    """Vrai si les points [t] forment un trait droit : leur écart à leur grand axe reste petit (une lame, pas un bras plié)."""
    n = len(t)
    mx = sum(p[0] for p in t) / n; my = sum(p[1] for p in t) / n
    sxx = sum((p[0] - mx) ** 2 for p in t) / n; syy = sum((p[1] - my) ** 2 for p in t) / n
    sxy = sum((p[0] - mx) * (p[1] - my) for p in t) / n
    # La plus petite valeur propre de la covariance : la variance en travers du trait.
    tr, det = sxx + syy, sxx * syy - sxy * sxy
    petit = tr / 2 - ((tr / 2) ** 2 - det) ** .5
    return petit ** .5 <= ecart


def hsv(c):
    return colorsys.rgb_to_hsv(int(c[0:2], 16) / 255, int(c[2:4], 16) / 255, int(c[4:6], 16) / 255)


class Carte:
    """La carte des zones d'une image, et ce qu'on demande souvent pour la remplir."""

    def __init__(self, g):
        self.g = g
        self.h, self.w = len(g), len(g[0])
        self.z = [[None] * self.w for _ in range(self.h)]

    def poser(self, points, lettre):
        for x, y in points:
            self.z[y][x] = lettre

    def lettres(self, lettre):
        return [(x, y) for y in range(self.h) for x in range(self.w) if self.z[y][x] == lettre]

    def libres(self, couleurs):
        return [(x, y) for y in range(self.h) for x in range(self.w) if self.g[y][x] in couleurs and self.z[y][x] is None]

    def voisins_majoritaires(self, couleurs, permises, tours=3):
        """Les pixels de [couleurs] encore sans zone prennent la zone (parmi [permises]) la plus présente autour d'eux."""
        for _ in range(tours):
            a_faire = []
            for x, y in self.libres(couleurs):
                compte = {}
                for dx, dy in V8:
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < self.w and 0 <= ny < self.h and self.z[ny][nx] in permises:
                        compte[self.z[ny][nx]] = compte.get(self.z[ny][nx], 0) + 1
                if compte:
                    a_faire.append((x, y, max(compte, key=compte.get)))
            if not a_faire:
                break
            for x, y, l in a_faire:
                self.z[y][x] = l


# ---------------------------------------------------------------------------------------------------------------------
# Le bandit lourd (pack « Bandits » de Sven Thole, 48 × 48)

B_BLEU = {"45576c", "384c67", "506882"}
B_OEIL = {"182537"}
B_BRUN = {"82553a", "724b36", "9f663d", "94603c", "986a3f", "b07740"}
B_PEAU = {"e3bf93", "d4ac7c"}
B_OR = {"dec537", "d3ba28", "e5cd4a", "b0a230"}
B_LAME = {"90a4c5", "aebacd", "738fc0", "a12643"}
B_SOMBRE = {"2d4362"}


def zones_bandit(nom, k, g):
    c = Carte(g)
    yeux = ou(g, B_OEIL)
    corps = [p for p in ou(g, set().union(B_BLEU, B_BRUN, B_PEAU, B_OEIL, {"e0e4cc", "cdd6b0", "e5e8cf"}))]
    if not corps:
        return c.z
    x0, y0, x1, y1 = boite(corps)
    haut = max(1, y1 - y0)
    d_oeil = distance(g, yeux) if yeux else None
    d_main = distance(g, ou(g, B_PEAU))
    lame = ou(g, B_LAME)
    d_lame = distance(g, lame)
    c.poser(lame, ARME)
    for x, y in ou(g, B_OR):
        tete = d_oeil[y][x] <= 6 if d_oeil else (y - y0) < haut * .3
        c.z[y][x] = CASQUE if tete else ARME
    # Le brun : les brassards (contre les mains, même levées près de la tête), la capuche (autour des yeux), le pantalon.
    for x, y in ou(g, B_BRUN):
        if d_main[y][x] <= (5 if g[y][x] in ("986a3f", "b07740") else 2):
            c.z[y][x] = GANTS
        elif d_oeil and d_oeil[y][x] <= 7 or not d_oeil and (y - y0) < haut * .28:
            c.z[y][x] = CASQUE
        elif d_main[y][x] <= 3:
            c.z[y][x] = GANTS
    # Le bleu : le masque (contre les yeux) ne change pas ; les bottes sont les morceaux du bas ; le reste, l'armure.
    for t in taches(g, lambda x, y: g[y][x] in B_BLEU or g[y][x] in B_SOMBRE):
        ys = [p[1] for p in t]
        bas = sum(ys) / len(ys) > y0 + haut * .72 and len(t) < 80
        for x, y in t:
            if d_oeil and d_oeil[y][x] <= 2:
                continue
            if g[y][x] in B_SOMBRE and d_lame[y][x] <= 1:
                c.z[y][x] = ARME
            else:
                c.z[y][x] = BOTTES if bas or y > y0 + haut * .84 else ARMURE
    return c.z


# ---------------------------------------------------------------------------------------------------------------------
# Hero Knight (Sven Thole, 100 × 55)

H_BLEU = {"2b488d", "042656"}
H_ROUGE = {"9c0000", "69001a", "a61508", "7d3b3b"}
H_GRIS = {"7e808f", "b3b8d4", "595657"}
H_BRUN = {"61330b", "74471a", "805125", "a66720"}
H_CHEVEU = {"321e0f"}
H_PEAU = {"efcea4", "cb885e"}
H_OR = {"e5af19"}
H_ECLAT = {"f9f4e0", "aed4e5", "d7d3d6", "f1f1f1"}


def zones_hero_knight(nom, k, g):
    c = Carte(g)
    peau = ou(g, H_PEAU)
    taches_peau = taches(g, lambda x, y: g[y][x] in H_PEAU)
    visage = max(taches_peau, key=lambda t: (len(t), -min(p[1] for p in t)), default=[]) if taches_peau else []
    # Le visage : la tache de peau la plus haute parmi les grandes ; les mains, les autres.
    grandes = [t for t in taches_peau if len(t) >= 6]
    if grandes:
        visage = min(grandes, key=lambda t: min(p[1] for p in t))
    mains = [p for t in taches_peau if t is not visage for p in t]
    d_visage = distance(g, visage) if visage else None
    d_main = distance(g, mains + ou(g, H_OR))
    corps = ou(g, set().union(H_BLEU, H_ROUGE, H_BRUN, H_CHEVEU, H_PEAU, {"191627", "0b0c0a"}))
    if not corps:
        return c.z
    x0, y0, x1, y1 = boite(corps)
    haut = max(1, y1 - y0)
    # Les éclats et les traînées : les grands morceaux clairs hors du corps.
    for t in taches(g, lambda x, y: g[y][x] in H_ECLAT or g[y][x] in H_GRIS):
        if any(g[y][x] in H_ECLAT for x, y in t) or len(t) >= 40 and not epais(t, 4):
            couleurs = {g[y][x] for x, y in t}
            if couleurs & H_ECLAT:
                c.poser(t, EFFET)
    # La lame : le gris clair long et mince qui touche la garde dorée, et la garde.
    d_or = distance(g, ou(g, H_OR))
    corps_pur = set(ou(g, H_BLEU | H_ROUGE | H_PEAU | H_CHEVEU | {"191627", "0b0c0a"} | H_BRUN))
    for t in taches(g, lambda x, y: g[y][x] in ("b3b8d4", "7e808f") and c.z[y][x] is None):
        mince = not epais(t, 2)
        loin = sum(1 for x, y in t if any((x + dx, y + dy) in corps_pur for dx, dy in V8)) * 3 <= len(t)
        bx0, by0, bx1, by1 = boite(t)
        couchee = mince and bx1 - bx0 >= 8 and by1 - by0 <= 4
        if any(d_or[y][x] <= 2 for x, y in t) and not epais(t, 3) or mince and loin and len(t) >= 5 or couchee:
            c.poser(t, ARME)
    c.poser(ou(g, H_OR), ARME)
    # Le bouclier : son blason bleu et rouge forme un morceau d'un seul tenant, séparé de la tunique et de l'écharpe
    # par son cerclage ; celui qui a du bleu et du rouge, loin du visage, le plus en avant. Puis son cerclage.
    cand = []
    for t in taches(g, lambda x, y: (g[y][x] in H_BLEU or g[y][x] in H_ROUGE) and c.z[y][x] is None, V4):
        cs = {g[y][x] for x, y in t}
        if len(t) >= 12 and cs & H_BLEU and cs & H_ROUGE and (not d_visage or min(d_visage[y][x] for x, y in t) > 3):
            bx0, by0, bx1, by1 = boite(t)
            if bx1 - bx0 <= 12:
                cand.append(t)
    if cand:
        bouclier = max(cand, key=lambda t: sum(p[0] for p in t) / len(t))
        c.poser(bouclier, BOUCLIER)
        for _ in range(2):
            bord = [(x, y) for x, y in c.libres(H_GRIS | H_CHEVEU)
                    if any(0 <= x + dx < c.w and 0 <= y + dy < c.h and c.z[y + dy][x + dx] == BOUCLIER for dx, dy in V4)
                    and not (d_visage and d_visage[y][x] <= 2)]
            c.poser(bord, BOUCLIER)
    for x, y in c.libres(H_BLEU):
        c.z[y][x] = ARMURE
    for x, y in c.libres({"7e808f", "b3b8d4", "595657"}):
        c.z[y][x] = ARMURE
    for x, y in c.libres(H_ROUGE):
        c.z[y][x] = ETOFFE
    for x, y in c.libres(H_CHEVEU):
        if d_visage and d_visage[y][x] <= 6:
            c.z[y][x] = CASQUE
    for x, y in c.libres(H_BRUN | H_CHEVEU):
        if g[y][x] in ("805125", "a66720") and d_visage and d_visage[y][x] <= 2:
            continue
        if d_main[y][x] <= 4:
            c.z[y][x] = GANTS
        elif (y - y0) > haut * .62:
            c.z[y][x] = BOTTES
        elif g[y][x] in H_CHEVEU:
            c.z[y][x] = ARMURE
    return c.z


# ---------------------------------------------------------------------------------------------------------------------
# La chevalière (« Knight player » de Jump_Button, 100 × 64)

K_CHEVEU = {"3f4191", "3c2155"}
K_GRIS = {"5e5e5e", "9d9d9d", "b1b1b1", "dadada", "dddddd", "d0d0d0", "c4c4c4", "50575e", "353c43", "6b7bbb"}
K_ROUGE = {"be2633", "9f2436", "862136", "752847", "5b2536", "3f263a"}
K_VIOLET = {"4c2372", "8190c5", "6a3a81", "4c4e71", "313967", "3b486a"}
K_LAME = {"415ec2"}
K_TRAINEE = {"4566bf", "b2dcef", "ffffff"}


def zones_knight_player(nom, k, g):
    c = Carte(g)
    corps = ou(g, K_GRIS | K_ROUGE | K_CHEVEU | {"ee9191", "f9d7c5", "b14869", "cf7179"})
    if not corps:
        return c.z
    x0, y0, x1, y1 = boite(corps)
    haut = max(1, y1 - y0)
    cheveux = ou(g, K_CHEVEU)
    c.poser(cheveux, CASQUE)
    d_cheveu = distance(g, cheveux)
    c.poser(ou(g, K_TRAINEE), EFFET)
    c.poser(ou(g, K_LAME), ARME)
    # La lame : le bleu foncé, et les tons clairs et gris collés à lui le long de la lame (ses reflets).
    for _ in range(2):
        bord = [(x, y) for x, y in c.libres(K_VIOLET | K_GRIS)
                if sum(1 for dx, dy in V8 if 0 <= x + dx < c.w and 0 <= y + dy < c.h and c.z[y + dy][x + dx] == ARME) >= 2]
        c.poser(bord, ARME)
    d_effet = distance(g, c.lettres(EFFET))
    d_lame = distance(g, c.lettres(ARME))
    # Le violet et le bleu clair : mèches (contre les cheveux), traînée, bouclier (épais), garde (mince, contre la lame).
    for t in taches(g, lambda x, y: g[y][x] in K_VIOLET and c.z[y][x] is None):
        cs = {g[y][x] for x, y in t}
        # Les mèches n'ont pas le bleu clair du cerclage du bouclier.
        clairs = sum(1 for x, y in t if g[y][x] == "8190c5")
        collés = sum(1 for x, y in t if d_cheveu[y][x] <= 1)
        contre_cheveux = "6a3a81" not in cs and (collés >= 6 or collés and clairs < 3)
        pres_effet = sum(1 for x, y in t if d_effet[y][x] <= 2) * 3 >= len(t)
        if contre_cheveux and min(y for x, y in t) < y0 + haut * .45:
            c.poser(t, CASQUE)
        elif pres_effet and "6a3a81" not in cs:
            c.poser(t, EFFET)
        elif "6a3a81" in cs or epais(t, 3) and len(t) >= 15:
            c.poser(t, BOUCLIER)
        elif min(d_lame[y][x] for x, y in t) <= 2 or not epais(t, 2):
            c.poser(t, ARME)
        else:
            c.poser(t, BOUCLIER)
    # Le gris : la cuirasse ; sous la jupe, les jambières (avec les bottes).
    for x, y in c.libres(K_GRIS):
        c.z[y][x] = BOTTES if (y - y0) > haut * .74 else ARMURE
    # Le rouge : le ruban dans les cheveux, les bottes (en bas), la jupe (au milieu).
    for x, y in ou(g, K_ROUGE):
        if d_cheveu[y][x] <= 1 and g[y][x] == "be2633":
            c.z[y][x] = CASQUE
        elif (y - y0) > haut * .8:
            c.z[y][x] = BOTTES
        else:
            c.z[y][x] = ETOFFE
    return c.z


# ---------------------------------------------------------------------------------------------------------------------
# Le chevalier (pack « knight-character-sprites » de craftpix, 128 × 128) : tout en métal du même gris. Les traits
# noirs du dessin le découpent en morceaux (casque, bras, cuirasse, bouclier, jambes) : c'est la forme qui décide.

P_TRAIT = {"050403", "0e0c0c", "000000", "0c0c0c", "171819", "1b1f21", "21181b", "010000", "000001", "000002", "272b3b",
           "1f2330", "212432", "252938", "262a39", "282b3b", "1b1f21"}
P_LAME = {"171516"}
P_GARDE = {"d39741", "855f39", "8c5b3e", "dba463", "f9a31b"}
P_ETOFFE = {"673931", "4f342f", "3b2027", "2d1b1e", "2d1b1e", "271f1b", "612721", "dfe0e8", "a69e9a", "807b7a", "595757",
            "21181b"}
P_TRAINEE = {"cbc6c1", "323232"}


def zones_knight_pack(nom, k, g):
    c = Carte(g)
    h, w = c.h, c.w
    vide = lambda x, y: not (0 <= x < w and 0 <= y < h) or g[y][x] is None
    d_vide = distance(g, [(x, y) for y in range(h) for x in range(w) if g[y][x] is None])
    # La lame : ses traits sombres, longs et minces, puis les tons clairs qui les bordent au bord du dessin.
    coeur = []
    for t in taches(g, lambda x, y: g[y][x] in P_LAME):
        bx0, by0, bx1, by1 = boite(t)
        if len(t) >= 4 and max(bx1 - bx0, by1 - by0) >= 5:
            coeur += t
    c.poser(coeur, ARME)
    for _ in range(2):
        bord = [(x, y) for x, y in c.libres(set(c2 for l in g for c2 in l if c2) - P_TRAIT - P_ETOFFE)
                if d_vide[y][x] <= 2 and any(0 <= x + dx < w and 0 <= y + dy < h and c.z[y + dy][x + dx] == ARME for dx, dy in V8)]
        c.poser(bord, ARME)
    # Ce qui est mince (loin de tout carré plein de 5 × 5) et long, près de la garde dorée : la lame aussi.
    plein = [(x, y) for y in range(h) for x in range(w)
             if all(0 <= x + dx < w and 0 <= y + dy < h and g[y + dy][x + dx] is not None for dy in range(-2, 3) for dx in range(-2, 3))]
    d_plein = distance(g, plein)
    d_garde = distance(g, ou(g, P_GARDE))
    for t in taches(g, lambda x, y: g[y][x] is not None and d_plein[y][x] >= 3 and g[y][x] not in P_ETOFFE and g[y][x] not in P_TRAINEE):
        bx0, by0, bx1, by1 = boite(t)
        if max(bx1 - bx0, by1 - by0) >= 8 and min(d_garde[y][x] for x, y in t) <= 5 and droit(t):
            c.poser(t, ARME)
            coeur += t
    d_lame = distance(g, coeur)
    for x, y in ou(g, P_GARDE):
        if d_lame[y][x] <= 4:
            c.z[y][x] = ARME
    poignee = [(x, y) for x, y in ou(g, P_GARDE) if c.z[y][x] == ARME]
    # Les traînées : des arcs clairs loin du corps.
    for t in taches(g, lambda x, y: g[y][x] in P_TRAINEE):
        if len(t) >= 6:
            c.poser(t, EFFET)
    corps = [(x, y) for y in range(h) for x in range(w) if g[y][x] is not None and c.z[y][x] is None]
    if not corps:
        return c.z
    x0, y0, x1, y1 = boite(corps)
    haut = max(1, y1 - y0)
    # Les morceaux entre les traits noirs. Son bouclier est du même métal que l'armure et change de forme à chaque
    # pose : impossible de le suivre d'une image à l'autre sans qu'il clignote, il suit donc la couleur de l'armure.
    morceaux = taches(g, lambda x, y: g[y][x] is not None and g[y][x] not in P_TRAIT and c.z[y][x] is None, V4)
    # À terre (plus large que haut), pas d'étages : tout le corps est l'armure.
    couche = x1 - x0 > haut * 1.5
    d_main = distance(g, poignee)
    for x, y in corps:
        if c.z[y][x] or g[y][x] in P_TRAIT:
            continue
        u = (y - y0) / haut
        if poignee and d_main[y][x] <= 4:
            c.z[y][x] = GANTS
        elif g[y][x] in P_ETOFFE:
            c.z[y][x] = ETOFFE
        elif u > .8 and not couche:
            c.z[y][x] = BOTTES
        else:
            c.z[y][x] = ARMURE
    if couche:
        return c.z
    # Le casque : les petits morceaux tout en haut (le timbre, la visière), et ceux qui les touchent sous eux de près.
    tete = [t for t in morceaux if len(t) < 70 and min(p[1] for p in t) < y0 + haut * .1 and max(p[1] for p in t) < y0 + haut * .32]
    for t in tete:
        c.poser([p for p in t if c.z[p[1]][p[0]] in (ARMURE, None)], CASQUE)
    # Ses traits noirs entre deux morceaux du casque en font partie (la fente de la visière garde son noir, sans zone).
    return c.z


# ---------------------------------------------------------------------------------------------------------------------
# Les héros

BANDIT = "Bandits/Sprites/Heavy Bandit"
HK = "Hero Knight/Sprites/HeroKnight"
KG = "Knight_player"

HEROS = {
    "bandit": dict(
        zip=os.path.join("Pixels", "Bandits.zip"), fichier="bandit", zones=zones_bandit, miroir=True,
        titre="le bandit lourd, du pack « Bandits » de Sven Thole (usage en jeu libre, pas de redistribution du pack)",
        animations=[
            ("bandit_idle", dossier(BANDIT + "/Idle/HeavyBandit_Idle_{k}.png", range(4))),
            ("bandit_run", dossier(BANDIT + "/Run/HeavyBandit_Run_{k}.png", range(8))),
            ("bandit_slash", coup(dossier(BANDIT + "/Attack/HeavyBandit_Attack_{k}.png", range(8)))),
            # La garde, quand il encaisse : sa pose de combat, l'épée levée.
            ("bandit_guard", dossier(BANDIT + "/Combat Idle/HeavyBandit_CombatIdle_{k}.png", range(4))),
            # Touché (l'image blanche du pack est laissée : le jeu fait son éclair), puis à terre.
            ("bandit_hurt", dossier(BANDIT + "/Hurt/HeavyBandit_Hurt_{k}.png", [1]) + dossier(BANDIT + "/Death/HeavyBandit_Death_{k}.png", [0])),
            # Sa chute : le début de sa relevée, à l'envers.
            ("bandit_fall", dossier(BANDIT + "/Hurt/HeavyBandit_Hurt_{k}.png", [1]) + dossier(BANDIT + "/Recover/HeavyBandit_Recover_{k}.png", [2, 1, 0])),
            ("bandit_rise", dossier(BANDIT + "/Recover/HeavyBandit_Recover_{k}.png", range(8))),
        ]),
    "hero_knight": dict(
        zip=os.path.join("Pixels", "Hero Knight.zip"), fichier="hero_knight", zones=zones_hero_knight, cheveux=True,
        titre="Hero Knight, du pack de Sven Thole (usage en jeu libre, pas de redistribution du pack)",
        animations=[
            ("hknight_idle", dossier(HK + "/Idle/HeroKnight_Idle_{k}.png", range(8))),
            ("hknight_run", dossier(HK + "/Run/HeroKnight_Run_{k}.png", range(10))),
            ("hknight_slash", coup(dossier(HK + "/Attack1/HeroKnight_Attack1_{k}.png", range(6)))),
            ("hknight_slash2", coup(dossier(HK + "/Attack2/HeroKnight_Attack2_{k}.png", range(6)))),
            ("hknight_slash3", coup(dossier(HK + "/Attack3/HeroKnight_Attack3_{k}.png", range(8)))),
            # La parade au bouclier, avec son éclair.
            ("hknight_guard", dossier(HK + "/Block/HeroKnight_Block_{k}.png", range(5))),
            ("hknight_hurt", dossier(HK + "/Hurt/HeroKnight_Hurt_{k}.png", [1, 2]) + dossier(HK + "/DeathNoBlood/HeroKnight_DeathNoBlood_{k}.png", [9])),
            ("hknight_fall", dossier(HK + "/DeathNoBlood/HeroKnight_DeathNoBlood_{k}.png", range(1, 10))),
        ]),
    "knight_player": dict(
        zip=os.path.join("Pixels", "Knight_player_1.4.zip"), fichier="chevaliere", zones=zones_knight_player, cheveux=True,
        titre="la chevalière, du pack « Knight player » de Jump_Button (usage en jeu libre, pas de redistribution du pack)",
        animations=[
            ("kgirl_idle", bande(KG + "/Idle_KG_2.png", 100, range(4))),
            ("kgirl_run", bande(KG + "/Walking_KG_2.png", 100, range(7))),
            ("kgirl_slash", coup(bande(KG + "/Attack_KG_1.png", 100, range(6)))),
            ("kgirl_slash2", coup(bande(KG + "/Attack_KG_2.png", 100, range(6)))),
            ("kgirl_slash3", coup(bande(KG + "/Attack_KG_3.png", 100, range(9)))),
            ("kgirl_slash4", coup(bande(KG + "/Attack_KG_4.png", 100, range(5)))),
            ("kgirl_sp_bash", coup(bande(KG + "/Shield_Bash_KG.png", 100, range(5)))),
            ("kgirl_sp_dash", coup(bande(KG + "/Dashing_KG_1.png", 100, range(4)))),
            ("kgirl_guard", bande(KG + "/Shield_Up_KG_1.png", 100, range(7))),
            ("kgirl_hurt", bande(KG + "/Hurt_KG_2.png", 100, [0, 1]) + bande(KG + "/Dying_KG_2.png", 100, [5])),
            ("kgirl_fall", bande(KG + "/Dying_KG_2.png", 100, range(6))),
            ("kgirl_rise", bande(KG + "/Landing_KG_2.png", 100, range(4))),
            # Dans sa fiche, de temps en temps : elle lève l'épée, boit une potion, fête sa victoire.
            ("kgirl_charm", bande(KG + "/Power_Up_KG_1.png", 100, range(10))),
            ("kgirl_charm2", bande(KG + "/Drinking_KG_1.png", 100, range(7))),
            ("kgirl_charm3", bande(KG + "/knight_win.png", 100, range(5))),
        ]),
}
KP = "Spritesheet 128/Knight_1"
HEROS["knight_pack"] = dict(
    zip="knight-character-sprites-pixel-art.zip", fichier="chevalier_acier", zones=zones_knight_pack,
    titre="le chevalier d'acier, du pack « knight-character-sprites » de craftpix (licence craftpix : usage en jeu libre)",
    # Le pack le peint trois fois (bleu acier, gris, rosé) : un seul suffit, l'équipement le teint.
    animations=[
        ("kpack_idle", bande(KP + "/Idle.png", 128, range(4))),
        ("kpack_run", bande(KP + "/Run.png", 128, range(7))),
        # Ses coups lisibles seulement (son choix du 27/11) : l'estoc et le coup en courant, puis le coup sauté en
        # spéciale. Les deux autres coups du pack (épée jetée en arrière, saut et coup de bouclier) sont trop brouillons.
        ("kpack_slash", coup(bande(KP + "/Attack 3.png", 128, range(4)))),
        ("kpack_slash2", coup(bande(KP + "/Run+Attack.png", 128, range(6)))),
        ("kpack_sp_jump", coup(bande(KP + "/Jump.png", 128, range(6)))),
        ("kpack_guard", bande(KP + "/Defend.png", 128, range(5))),
        ("kpack_hurt", bande(KP + "/Hurt.png", 128, range(2)) + bande(KP + "/Dead.png", 128, [5])),
        ("kpack_fall", bande(KP + "/Dead.png", 128, range(6))),
    ])
PILOTE = ("idle", "run", "slash", "hurt")

# Par héros, par animation et par image : (zone ou ".", x0, y0, x1, y1) dans l'image du pack, bords compris, puis
# éventuellement les zones concernées (toutes sinon) et les couleurs concernées. Appliquées après la règle, dans l'ordre.
CORRECTIONS = {}


# ---------------------------------------------------------------------------------------------------------------------
# Fabrication


def preparer(cle, racine, pilote=False):
    hero = HEROS[cle]
    z = Zip(os.path.join(racine, hero["zip"]))
    out = {}
    pied = None
    for nom, specs in hero["animations"]:
        if pilote and nom.split("_", 1)[1] not in PILOTE:
            continue
        ims = [charger(z, s) for s in specs]
        if hero.get("miroir"):
            # Le pack le dessine tourné vers la gauche : l'équipe regarde à droite.
            ims = [im.transpose(Image.Transpose.FLIP_LEFT_RIGHT) for im in ims]
        grilles = [grille(im) for im in ims]
        zones = [hero["zones"](nom, k, g) for k, g in enumerate(grilles)]
        for k, (g, zz) in enumerate(zip(grilles, zones)):
            for (lettre, x0, y0, x1, y1, *quoi) in CORRECTIONS.get(cle, {}).get(nom, {}).get(k, []):
                for y in range(y0, y1 + 1):
                    for x in range(x0, x1 + 1):
                        if g[y][x] is not None and (not quoi or zz[y][x] in quoi[0]) and (len(quoi) < 2 or g[y][x] in quoi[1]):
                            zz[y][x] = None if lettre == "." else lettre
        if pied is None:
            # Les pieds : sous le corps de la première image de repos, au milieu de ses pieds (le dixième du bas) ; le
            # corps sans l'arme, l'effet ni l'étoffe (une cape au vent n'élargit pas le héros).
            g, zz = grilles[0], zones[0]
            corps = [(x, y) for y in range(len(g)) for x in range(len(g[0])) if g[y][x] is not None and zz[y][x] not in (ARME, EFFET, ETOFFE)]
            bx0, by0, bx1, by1 = boite(corps)
            bas = [x for x, y in corps if y >= by1 - (by1 - by0) // 10]
            pied = ((min(bas) + max(bas) + 1) // 2, by1 + 1, bx1 + 1 - bx0, by1 + 1 - by0)
        pts = [(x, y) for g in grilles for y in range(len(g)) for x in range(len(g[0])) if g[y][x] is not None]
        b0, b1, b2, b3 = boite(pts)
        b = (b0, b1, b2 + 1, b3 + 1)
        tete = [len(grilles), b[2] - b[0], b[3] - b[1], pied[0] - b[0], pied[1] - b[1], pied[2], pied[3], 0]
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


def ecrire(cle, dessins):
    hero = HEROS[cle]
    script = "tools/rpg/convertir_nouveaux_heros.py " + cle
    lignes = ["; " + hero["titre"][0].upper() + hero["titre"][1:] + " : habit de héros de l'Aventure.",
              "; Dessins intacts, posés sur une couche plus fine que la bande. Fabriqué par " + script + ".", ""]
    cartes = ["; Les zones, image par image : a casque, b armure, c gants, d bottes, e bouclier, f arme, g effet, h étoffe.",
              "; Fabriqué par " + script + " : corriger CORRECTIONS et le relancer.", ""]
    n = len(pxpack.ALPHABET)
    for nom, (grilles, zones, b, tete) in dessins.items():
        palette = []
        vu = set()
        for g in grilles:
            for y in range(b[1], b[3]):
                for x in range(b[0], b[2]):
                    c = g[y][x]
                    if c is not None and c not in vu:
                        vu.add(c)
                        palette.append(c)
        assert len(palette) <= pxpack.MAX_COLORS, (nom, len(palette))
        paires = len(palette) > n
        lettre = {c: (pxpack.ALPHABET[i // n] + pxpack.ALPHABET[i % n] if paires else pxpack.ALPHABET[i]) for i, c in enumerate(palette)}
        lignes.append("@" + nom + " " + " ".join(str(v) for v in tete))
        lignes.append(("~~" if paires else "~") + " ".join(palette))
        cartes.append("@" + nom + "_zones " + " ".join(str(v) for v in tete))
        cartes.append("~" + " ".join("%06x" % (i + 1) for i in range(len(ZONES))))
        for g, zz in zip(grilles, zones):
            for y in range(b[1], b[3]):
                lignes.append(rangee(["." if g[y][x] is None else lettre[g[y][x]] for x in range(b[0], b[2])]))
                cartes.append(rangee([zz[y][x] or "." for x in range(b[0], b[2])]))
        lignes.append("")
        cartes.append("")
    for fichier, texte in ((hero["fichier"] + ".txt", lignes), (hero["fichier"] + "_zones.txt", cartes)):
        with open(os.path.join(ASSETS, "personnages", fichier), "w", encoding="utf-8", newline="\n") as f:
            f.write("\n".join(texte))
        print(fichier, os.path.getsize(os.path.join(ASSETS, "personnages", fichier)) // 1024, "Ko")


# ---------------------------------------------------------------------------------------------------------------------
# Planches : les zones, puis des tenues (les mêmes calculs que RpgArt.zonedAnim)

TEINTES = {CASQUE: (255, 0, 255), ARMURE: (0, 230, 255), GANTS: (40, 90, 255), BOTTES: (40, 220, 60),
           BOUCLIER: (255, 140, 0), ARME: (255, 235, 0), EFFET: (255, 255, 255), ETOFFE: (230, 30, 60)}


def rgb(c):
    return int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16)


def borne(v, a, b):
    return max(a, min(b, v))


def reperes(dessins):
    """La valeur moyenne de chaque zone dans l'animation de repos : le ton moyen, qui prend la valeur de la pièce."""
    nom = next(n for n in dessins if n.endswith("_idle"))
    grilles, zones, _, _ = dessins[nom]
    somme = {z: [0.0, 0] for z in ZONES}
    for g, zz in zip(grilles, zones):
        for y, ligne in enumerate(g):
            for x, c in enumerate(ligne):
                if c is not None and zz[y][x]:
                    somme[zz[y][x]][0] += hsv(c)[2]
                    somme[zz[y][x]][1] += 1
    return {z: (s / n if n else .5) for z, (s, n) in somme.items()}


def teindre(couleur, z, t, ref):
    """La couleur d'un pixel de la zone [z] quand sa pièce a la teinte [t] (teinte, saturation, valeur) : RpgArt.zonedAnim."""
    h, s, v = hsv(couleur)
    th, ts, tv = t
    metal = s < .3 or .5 <= h <= .72 and s < .5
    if z == CASQUE:
        h, s, v = th, min(1, max(s, .35) * ts / .7), v * (.45 + .55 * tv)
    elif z == EFFET:
        h, s = th, min(1, ts * (.6 if v > .9 else .9))
    elif z == ARME and metal:
        h, s, v = th, ts * (.25 if v > .9 else .5), min(1, v * (.75 + .3 * tv))
    elif z == ARME:
        h, s, v = th, min(1, ts * 1.05), min(1, v / .7 * borne(tv, .45, .9))
    elif metal and z != ETOFFE:
        h, s, v = th, min(1, ts * .45), min(1, v * (.8 + .3 * tv))
    else:
        r = max(.12, ref[z])
        h, s, v = th, min(1, ts * (.95 if v < r * 1.5 else .55)), min(1, v / r * borne(tv, .35, .9))
    r, g, b = colorsys.hsv_to_rgb(h, s, v)
    return round(r * 255), round(g * 255), round(b * 255)


def poser(toile, dessin, k, x, pied, tenue=None, ref=None, zones_vives=False):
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
                couleur = teindre(c, lettre, t, ref) if t else rgb(c)
            px, py = x - tete[3] + xx - b[0], pied - tete[4] + yy - b[1]
            if 0 <= px < toile.width and 0 <= py < toile.height:
                toile.putpixel((px, py), couleur + (255,))


def controle(dessins, chemin, zoom):
    for nom, d in dessins.items():
        grilles, zones, b, tete = d
        w, h = b[2] - b[0], b[3] - b[1]
        n = len(grilles)
        par = max(1, min(6, 1400 // (2 * w + 12)))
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


def blade(icone):
    """La couleur la plus présente d'une icône (RpgArt.blade)."""
    n = [0] * 13
    somme = [[0, 0, 0] for _ in range(13)]
    for p in (icone.get_flattened_data() if hasattr(icone, 'get_flattened_data') else icone.getdata()):
        if p[3] < 128:
            continue
        h, s, v = colorsys.rgb_to_hsv(p[0] / 255, p[1] / 255, p[2] / 255)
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
          ("item_hat_2_8", "item_body_1_12", "item_gloves_0_9", "item_boots_3_7", "item_shield_0_4", "item_weapon_0_4")]


def proposition(dessins, chemin, zoom, cheveux=False):
    """Le héros nu puis dans quatre tenues : les icônes portées à gauche, une image de chaque animation."""
    voulus = {n for t in TENUES for n in t}
    icones = {n: fr[0] for n, fr in pxpack.read(os.path.join(ASSETS, "objets", "equipement.txt")) if n in voulus}
    ref = reperes(dessins)
    poses = [(n, min(len(d[0]) - 1, len(d[0]) // 2)) for n, d in dessins.items()][:7]
    largeurs = [dessins[n][2][2] - dessins[n][2][0] for n, _ in poses]
    hh = max(d[2][3] - d[2][1] for d in dessins.values()) + 4
    lw = sum(largeurs) + 8 * len(poses)
    lh = max(hh * zoom, 130)
    toile = Image.new("RGBA", (200 + lw * zoom, lh * (1 + len(TENUES))), (118, 134, 168, 255))
    for r in range(1 + len(TENUES)):
        tenue = None
        if r:
            noms = TENUES[r - 1]
            for q, n in enumerate(noms):
                if n in icones:
                    ic = icones[n].resize((icones[n].width // 2, icones[n].height // 2), Image.NEAREST)
                    toile.alpha_composite(ic, (4 + (q % 3) * 64 + (60 - ic.width) // 2, r * lh + 4 + (q // 3) * 62))
            couleurs = [colorsys.rgb_to_hsv(*[v / 255 for v in blade(icones[n])]) if n in icones else None for n in noms]
            # Un casque d'acier gris ne fait pas grisonner qui a des cheveux : ils gardent leur couleur.
            if cheveux and couleurs[0] and couleurs[0][1] < .2:
                couleurs[0] = None
            tenue = dict(zip((CASQUE, ARMURE, GANTS, BOTTES, BOUCLIER, ARME), couleurs))
            tenue[EFFET] = tenue[ARME]
            tenue[ETOFFE] = tenue[ARMURE]
        rang = Image.new("RGBA", (lw, hh), (0, 0, 0, 0))
        x = 0
        for (n, k), w in zip(poses, largeurs):
            d = dessins[n]
            poser(rang, d, k, x + d[3][3], hh - 2, tenue, ref)
            x += w + 8
        rang = rang.resize((lw * zoom, hh * zoom), Image.NEAREST)
        toile.alpha_composite(rang, (200, r * lh + lh - hh * zoom))
    toile.save(chemin)


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    pilote = "--pilote" in sys.argv
    cles = list(HEROS) if args[0] == "tous" else [args[0]]
    for cle in cles:
        dessins = preparer(cle, args[1], pilote)
        if not pilote:
            ecrire(cle, dessins)
        if len(args) > 2:
            dossier_ = os.path.join(args[2], cle)
            os.makedirs(dossier_, exist_ok=True)
            hauteur = max(d[2][3] - d[2][1] for d in dessins.values())
            zoom = 4 if hauteur < 60 else 3 if hauteur < 100 else 2
            controle(dessins, dossier_, zoom)
            proposition(dessins, os.path.join(dossier_, "tenues.png"), zoom, HEROS[cle].get("cheveux", False))
            print("repères", {z: round(v, 2) for z, v in reperes(dessins).items()})


if __name__ == "__main__":
    main()
