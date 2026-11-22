"""Range la guerrière du pack « Warrior » (Clembod, V1.3) dans la bibliothèque pixel commune, avec sa carte de zones.

    python -I tools/pixel/convertir_guerriere.py "<dossier Warrior du pack>" [dossier des planches de contrôle]

Écrit dans app/src/main/assets/pixel, au format de games/pixel/PxPack.kt :
  personnages/guerriere.txt        toutes les animations du pack (voir ANIMATIONS), ancrées aux pieds ;
  personnages/guerriere_zones.txt  pour chaque dessin un dessin `<dessin>_zones` où chaque lettre est une zone, à
                                   repeindre par PxPack.zoned (la lettre a est la zone 1, b la zone 2…) :
        a  cheveux     b  peau        c  yeux (l'iris)   d  armure (plaques et manches sombres)   e  jambières
        f  gants (les mains)          g  jupe            h  dorures         i  lame (et les traînées des coups)
        j  poussière   k  épée au dos (l'épée rangée : poignée et bout de lame visibles, à peindre comme la lame,
                          en plus sombre)
     Sans zone (0) : le blanc des yeux, les cils.
et, dans le dossier des planches de contrôle s'il est donné :
  controle_guerriere_zones.png   chaque image en grand, puis la même avec ses zones en couleurs franches ;
  controle_guerriere_tenues.png  la guerrière repeinte zone par zone dans quelques tenues (comme le ferait un jeu).

Dans un jeu : PxLibrary.pack(assets, "personnages/guerriere", "personnages/guerriere_zones"), puis PxPack.zoned.

Toutes les images du pack partagent la même origine (les cases de 69 × 44 de sa grande planche) : un seul point des
pieds (PIED_X, SOL) vaut pour toutes les animations, et chaque dessin est recadré sur ce qu'il occupe.
Les zones sont trouvées par les couleurs ; les jambières, les mains et l'épée au dos par la forme, POIGNEES et
CORRECTIONS forcent ce que la règle rate. Les variantes « poussière » et « éclair » reprennent les zones de l'image sans effet.
"""
import colorsys
import os
import sys
from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pxpack  # noqa: E402

ROOT = sys.argv[1]
CONTROLE = sys.argv[2] if len(sys.argv) > 2 else None
LARGE, HAUT = 69, 44
# Le point des pieds de la guerrière debout, dans la case de 69 × 44 : le milieu de ses deux pieds, et la ligne du sol
# (la première rangée vide sous les pieds).
PIED_X, SOL = 26, 43

# nom -> (dossier du pack, dossier de la même animation sans effet ou None, ne garder que la première image ?)
ANIMATIONS = [
    ("warrior_idle", "idle", None, False),
    ("warrior_run", "Run", None, False),
    ("warrior_attack", "Attack", None, False),
    ("warrior_crouch", "Crouch", None, False),
    ("warrior_jump", "Jump", None, False),
    ("warrior_jump_to_fall", "UptoFall", None, False),
    ("warrior_fall", "Fall", None, False),
    ("warrior_dash", "Dash_NoDust", None, False),
    ("warrior_dash_dust", "Dash", "Dash_NoDust", False),
    ("warrior_dash_attack", "Dash-Attack_noDust", None, False),
    ("warrior_dash_attack_dust", "Dash Attack", "Dash-Attack_noDust", False),
    ("warrior_slide", "SlideNoEffect", None, False),
    ("warrior_slide_dust", "Slide", "SlideNoEffect", False),
    ("warrior_wall_slide", "WallSlide_NoDust", None, False),
    ("warrior_wall_slide_dust", "WallSlide", "WallSlide_NoDust", False),
    ("warrior_edge_grab", "EdgeGrab", None, False),
    ("warrior_edge_idle", "Edge-Idle", None, False),
    ("warrior_ladder", "Ladder-Grab", None, False),
    ("warrior_hurt", "HurtnoEffect", None, False),
    ("warrior_death", "DeathnoEffect", None, False),
    # L'image « éclair » du pack : la première image de touchée et de mort, dans des couleurs pâles. Seule cette image
    # change dans ses dossiers « Effect » : on ne range qu'elle, à montrer à la place de la première image.
    ("warrior_hurt_flash", "Hurt-Effect", "HurtnoEffect", True),
    ("warrior_death_flash", "Death-Effect", "DeathnoEffect", True),
]

CHEVEUX, PEAU, YEUX, ARMURE, JAMBES, GANTS, JUPE, DORURE, LAME, POUSSIERE, AU_DOS = range(1, 12)
NOMS = {CHEVEUX: "cheveux", PEAU: "peau", YEUX: "yeux", ARMURE: "armure", JAMBES: "jambières", GANTS: "gants",
        JUPE: "jupe", DORURE: "dorures", LAME: "lame", POUSSIERE: "poussière", AU_DOS: "épée au dos"}
# Les couleurs du pack et leur zone. Le blanc d'œil (fbffe2) et le noir (120022) touchant la peau sont l'œil : sans zone.
COULEURS = {
    "7d311a": CHEVEUX, "4d0f0a": CHEVEUX,
    "fcdca0": PEAU, "ec8d2f": PEAU,
    "2e5887": YEUX,
    "7e8e93": ARMURE, "3f4b4e": ARMURE,
    "2c2c2c": ARMURE,
    "560b28": JUPE, "320632": JUPE, "120022": JUPE,
    "f2bf57": DORURE, "b05f28": DORURE, "fbffe2": DORURE,
    "fcfcfc": LAME, "c3cbdb": LAME, "8173a8": LAME, "176f72": LAME,
    "a2a2a2": POUSSIERE,
}
GRIS = {"7e8e93", "3f4b4e"}
# Le noir le plus sombre (120022) fait les mains, les ombres de la jupe et les cils : une tache de ce noir est une
# main quand elle touche plus le bras (gris, manche, lame tenue) que la jupe.
NOIR = "120022"
TISSU = {"560b28", "320632"}
BRAS = GRIS | {"2c2c2c", "fcfcfc", "c3cbdb", "8173a8", "f2bf57", "b05f28"}
# L'épée rangée dans le dos : sa lame (couleurs de LAMES) et sa poignée (POIGNEE : pommeau sombre, fusée dorée, et
# le gris du pommeau au bout). La poignée dépasse derrière l'épaule ou au-dessus de la tête ; elle est cherchée sur la
# droite qui va du bout le plus éloigné de la lame vers la lame (l'épée est droite), voir poignee().
LAMES = {"fcfcfc", "c3cbdb", "8173a8"}
POIGNEE = {"2c2c2c", "f2bf57", "b05f28"}
# Dossier du pack -> True si l'épée y est toujours au dos, ou les numéros d'images où elle l'est.
RANGEE = {"idle": True, "Run": True, "Crouch": True, "Jump": True, "UptoFall": True, "Fall": True, "Dash_NoDust": True,
          "SlideNoEffect": True, "WallSlide_NoDust": True, "EdgeGrab": True, "Edge-Idle": True, "Ladder-Grab": True,
          "HurtnoEffect": True, "Dash-Attack_noDust": {0, 8, 9}}
# La poignée là où la règle se trompe : (dossier, image) -> rectangles (x0, y0, x1, y1) dans la case de 69 × 44, bords
# compris, dont on prend les pixels de POIGNEE et de gris ; une liste vide : la poignée est cachée (derrière la tête).
POIGNEES = {
    ("Run", 4): [],
    ("EdgeGrab", 0): [], ("EdgeGrab", 1): [],
    ("Ladder-Grab", 2): [(24, 12, 25, 13), (25, 14, 26, 14), (26, 15, 28, 15), (27, 16, 27, 16)],
    ("Ladder-Grab", 5): [(23, 14, 24, 15), (24, 16, 26, 16), (25, 17, 27, 17), (26, 18, 26, 18)],
}
CHEVEUX_C = {"7d311a", "4d0f0a"}
PRES_DU_VISAGE = {"fbffe2", "120022"}
VISAGE = {"fcdca0", "ec8d2f", "2e5887"}
V8 = [(dx, dy) for dx in (-1, 0, 1) for dy in (-1, 0, 1) if dx or dy]

# Par dessin et par image (numéro à partir de 0) : (zone, x0, y0, x1, y1) dans la case de 69 × 44, bords compris,
# puis éventuellement les zones touchées (toutes sinon). Appliquées après la règle, dans l'ordre.
MAIN_DROITE = [(GANTS, 34, 28, 35, 30, (JUPE,)), (GANTS, 33, 29, 33, 29, (JUPE,))]
CORRECTIONS = {
    # Au repos, le poing droit touche l'ombre de la jupe : la règle des mains le prend pour la jupe.
    "warrior_idle": {0: MAIN_DROITE, 1: MAIN_DROITE, 5: MAIN_DROITE},
}


def charger(dossier):
    p = os.path.join(ROOT, "Individual Sprite", dossier)
    noms = sorted(os.listdir(p), key=lambda s: int(s.rsplit("_", 1)[1].split(".")[0]))
    out = []
    for n in noms:
        im = Image.open(os.path.join(p, n)).convert("RGBA")
        px = im.load()
        out.append([[("%02x%02x%02x" % px[x, y][:3]) if x < im.width and px[x, y][3] >= 128 else None for x in range(LARGE)]
                    for y in range(HAUT)])
    return out


def taches(dedans):
    vus, out = set(), []
    for y in range(HAUT):
        for x in range(LARGE):
            if (x, y) in vus or not dedans(x, y):
                continue
            tache, pile = {(x, y)}, [(x, y)]
            while pile:
                a, b = pile.pop()
                for dx, dy in V8:
                    q = (a + dx, b + dy)
                    if 0 <= q[0] < LARGE and 0 <= q[1] < HAUT and q not in tache and dedans(*q):
                        tache.add(q)
                        pile.append(q)
            vus |= tache
            out.append(tache)
    return out


def vide(g, x, y):
    return not (0 <= x < LARGE and 0 <= y < HAUT) or g[y][x] is None


def mince(g, x, y):
    """Du vide des deux côtés, à un ou deux pixels, dans une même direction : un bâton qui dépasse."""
    for dx, dy in ((1, 0), (0, 1), (1, 1), (1, -1)):
        if (vide(g, x + dx, y + dy) or vide(g, x + 2 * dx, y + 2 * dy)) and (vide(g, x - dx, y - dy) or vide(g, x - 2 * dx, y - 2 * dy)):
            return True
    return False


def poignee(g, dossier, k):
    """Les pixels de la poignée de l'épée rangée : le bout mince près des cheveux le plus loin de la lame, puis ce
    qui suit la droite de ce bout vers la lame sur 9 pixels (2 de large), et le pommeau gris au-delà du bout."""
    if (dossier, k) in POIGNEES:
        return {(x, y) for x0, y0, x1, y1 in POIGNEES[(dossier, k)] for y in range(y0, y1 + 1) for x in range(x0, x1 + 1)
                if g[y][x] in POIGNEE | GRIS}
    lame = [(x, y) for y in range(HAUT) for x in range(LARGE) if g[y][x] in LAMES]
    cheveux = [(x, y) for y in range(HAUT) for x in range(LARGE) if g[y][x] in CHEVEUX_C]
    if not lame or not cheveux:
        return set()
    bx, by = sum(p[0] for p in lame) / len(lame), sum(p[1] for p in lame) / len(lame)
    bouts = [(x, y) for y in range(HAUT) for x in range(LARGE) if g[y][x] in POIGNEE and mince(g, x, y)
             and min((x - a) ** 2 + (y - b) ** 2 for a, b in cheveux) <= 10]
    if not bouts:
        return set()
    tx, ty = max(bouts, key=lambda p: (p[0] - bx) ** 2 + (p[1] - by) ** 2)
    n = ((bx - tx) ** 2 + (by - ty) ** 2) ** .5
    dx, dy = (bx - tx) / n, (by - ty) / n

    def sur_la_droite(x, y):
        s = (x - tx) * dx + (y - ty) * dy
        q = abs((x - tx) * dy - (y - ty) * dx)
        return q <= 1.3 and ((-6 <= s <= 9 and g[y][x] in POIGNEE) or (-3 <= s < 0 and g[y][x] in GRIS))
    out, pile = {(tx, ty)}, [(tx, ty)]
    while pile:
        a, b = pile.pop()
        for ex, ey in V8:
            q = (a + ex, b + ey)
            if not vide(g, *q) and q not in out and sur_la_droite(*q):
                out.add(q)
                pile.append(q)
    return out


def zones_image(g, dossier=None, k=0):
    """La zone de chaque pixel d'une image sans effet ([dossier] et [k] : son dossier du pack et son numéro)."""
    z = [[0] * LARGE for _ in range(HAUT)]
    for y in range(HAUT):
        for x in range(LARGE):
            c = g[y][x]
            if c is None:
                continue
            z[y][x] = COULEURS.get(c, 0)
            if c in PRES_DU_VISAGE and any(0 <= x + dx < LARGE and 0 <= y + dy < HAUT and g[y + dy][x + dx] in VISAGE for dx, dy in V8):
                z[y][x] = 0
    # Les mains : les taches du noir le plus sombre qui touchent plus le bras que la jupe (pas les cils).
    for t in taches(lambda x, y: g[y][x] == NOIR and z[y][x] == JUPE):
        autour = [g[y + dy][x + dx] for x, y in t for dx, dy in V8 if not vide(g, x + dx, y + dy) and (x + dx, y + dy) not in t]
        if sum(c in BRAS for c in autour) >= sum(c in TISSU for c in autour) and any(c in BRAS for c in autour):
            for x, y in t:
                z[y][x] = GANTS
    # Les jambières : les taches de gris qui ne touchent ni la tête (cheveux, peau), ni une manche sombre, ni une main.
    # Le buste touche le cou et les cheveux, les bras touchent les manches et les mains ; les jambes ne touchent que la
    # jupe et les genouillères.
    for t in taches(lambda x, y: g[y][x] in GRIS):
        bords = [(x + dx, y + dy) for x, y in t for dx, dy in V8 if not vide(g, x + dx, y + dy) and (x + dx, y + dy) not in t]
        if not any(z[b][a] in (CHEVEUX, PEAU, GANTS) or g[b][a] == "2c2c2c" for a, b in bords):
            for x, y in t:
                z[y][x] = JAMBES
    # L'épée rangée dans le dos : la lame visible et la poignée.
    rangee = RANGEE.get(dossier)
    if rangee is True or (rangee and k in rangee):
        for x, y in poignee(g, dossier, k):
            z[y][x] = AU_DOS
        for y in range(HAUT):
            for x in range(LARGE):
                if g[y][x] in LAMES:
                    z[y][x] = AU_DOS
    return z


def corriger(nom, k, g, z):
    for c in CORRECTIONS.get(nom, {}).get(k, []):
        zone, x0, y0, x1, y1 = c[:5]
        seules = c[5] if len(c) > 5 else None
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                if g[y][x] is not None and (seules is None or z[y][x] in seules):
                    z[y][x] = zone


def cadre(images):
    xs = [x for g in images for row in g for x, c in enumerate(row) if c is not None]
    ys = [y for g in images for y, row in enumerate(g) if any(c is not None for c in row)]
    return min(xs), min(ys), max(xs), max(ys)


def rle(ligne):
    out, run, last = [], 0, None
    for ch in ligne:
        if ch == last:
            run += 1
        else:
            if last is not None:
                out.append((str(run) if run > 1 else "") + last)
            run, last = 1, ch
    out.append((str(run) if run > 1 else "") + last)
    return "".join(out)


def ecrire(nom, images, palette, lettre, x0, y0, x1, y1, repos):
    """Un dessin au format PxPack : en-tête, palette, lignes. lettre(c) rend la lettre d'une case."""
    w, h = x1 - x0 + 1, y1 - y0 + 1
    lignes = ["@%s %d %d %d %d %d %d %d 0" % (nom, len(images), w, h, PIED_X - x0, SOL - y0, repos[0], repos[1]),
              "~" + " ".join(palette)]
    for g in images:
        for y in range(y0, y1 + 1):
            lignes.append(rle([lettre(g[y][x]) for x in range(x0, x1 + 1)]))
    return "\n".join(lignes) + "\n"


def main():
    dessins, zones = [], []
    repos = None
    for nom, dossier, sans_effet, premiere in ANIMATIONS:
        images = charger(dossier)
        if sans_effet:
            base = charger(sans_effet)
            zz = []
            for k, g in enumerate(images):
                z0 = zones_image(base[k], sans_effet, k)
                corriger(nom.replace("_dust", "").replace("_flash", ""), k, base[k], z0)
                # La variante reprend les zones de l'image sans effet ; ce qui n'y est pas, ou qui est gris
                # poussière, est de la poussière (ou, pour l'éclair, garde la zone de l'image sans effet).
                z = [[(POUSSIERE if g[y][x] == "a2a2a2" or base[k][y][x] is None else z0[y][x]) if g[y][x] is not None else 0
                      for x in range(LARGE)] for y in range(HAUT)]
                zz.append(z)
        else:
            zz = []
            for k, g in enumerate(images):
                z = zones_image(g, dossier, k)
                corriger(nom, k, g, z)
                zz.append(z)
        if premiere:
            images, zz = images[:1], zz[:1]
        if repos is None:
            x0, y0, x1, y1 = cadre(images)
            repos = (x1 - x0 + 1, y1 - y0 + 1)
        x0, y0, x1, y1 = cadre(images)
        couleurs = []
        for g in images:
            for row in g:
                for c in row:
                    if c is not None and c not in couleurs:
                        couleurs.append(c)
        assert len(couleurs) <= len(pxpack.ALPHABET), nom
        lettres = {c: pxpack.ALPHABET[i] for i, c in enumerate(couleurs)}
        dessins.append(ecrire(nom, images, couleurs, lambda c: lettres[c] if c else ".", x0, y0, x1, y1, repos))
        # Les zones : la lettre a est la zone 1, et toutes les zones sont dans la palette, même absentes. Un pixel
        # sans zone reste vide dans le dessin des zones (PxPack.zoned lit alors la zone 0).
        zgrilles = [[[z[y][x] if images[k][y][x] is not None else 0 for x in range(LARGE)] for y in range(HAUT)] for k, z in enumerate(zz)]
        zones.append(ecrire(nom + "_zones", zgrilles, ["%06x" % n for n in range(1, len(NOMS) + 1)],
                            lambda n: "." if n <= 0 else pxpack.ALPHABET[n - 1], x0, y0, x1, y1, repos))
        if CONTROLE:
            controle.append((nom, images, zz))
    entete = ["La guerrière du pack « Warrior » de Clembod (V1.3, https://clembod.itch.io) : toutes ses animations, ancrées aux pieds.",
              "Fabriqué par tools/pixel/convertir_guerriere.py. Ne pas retoucher à la main."]
    entete_z = ["Les zones de la guerrière, image par image : a cheveux, b peau, c yeux, d armure (et manches sombres), e jambières,",
                "f gants (les mains), g jupe, h dorures, i lame et traînées, j poussière, k épée au dos (à peindre comme la lame, en",
                "plus sombre). Fabriqué par tools/pixel/convertir_guerriere.py : corriger POIGNEES ou CORRECTIONS dans le script."]
    print("personnages/guerriere : %d Ko" % pxpack.write("personnages/guerriere", entete, dessins))
    print("personnages/guerriere_zones : %d Ko" % pxpack.write("personnages/guerriere_zones", entete_z, zones))


# --- Planches de contrôle ---------------------------------------------------------------------------------------
controle = []
TEINTES = {CHEVEUX: (230, 120, 40), PEAU: (255, 220, 180), YEUX: (60, 200, 255), ARMURE: (120, 140, 255),
           JAMBES: (40, 230, 120), GANTS: (240, 60, 200), JUPE: (200, 30, 40), DORURE: (255, 230, 0),
           LAME: (255, 255, 255), POUSSIERE: (150, 110, 70), AU_DOS: (0, 255, 255), 0: (20, 20, 20)}


def image_de(g, z=None, teinte=None):
    im = Image.new("RGBA", (LARGE, HAUT))
    px = im.load()
    for y in range(HAUT):
        for x in range(LARGE):
            c = g[y][x]
            if c is None:
                continue
            rgb = tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))
            if z is not None and teinte is None:
                rgb = TEINTES[z[y][x]]
            elif teinte is not None:
                rgb = teinte(z[y][x], rgb)
            px[x, y] = rgb + (255,)
    return im


def planche_controle(dossier):
    S = 4
    blocs = []
    for nom, images, zz in controle:
        blocs.append((nom, [image_de(g) for g in images], [image_de(g, z) for g, z in zip(images, zz)]))
    par_ligne = 6
    rangs = []
    for nom, ims, zs in blocs:
        for i in range(0, len(ims), par_ligne):
            rangs.append(("%s %d-%d" % (nom, i, min(i + par_ligne, len(ims)) - 1), ims[i:i + par_ligne], zs[i:i + par_ligne]))
    W = 8 + par_ligne * 2 * (LARGE * S + 4) + 20
    H = 30 + len(rangs) * (HAUT * S + 18)
    out = Image.new("RGBA", (W, H), (70, 84, 70, 255))
    d = ImageDraw.Draw(out)
    legende = "   ".join("%s=%s" % (NOMS[k].replace("è", "e"), "#%02x%02x%02x" % TEINTES[k]) for k in NOMS)
    d.text((6, 8), legende, fill=(255, 255, 255, 255))
    y = 30
    for nom, ims, zs in rangs:
        d.text((6, y), nom, fill=(255, 255, 160, 255))
        x = 6
        for a, b in zip(ims, zs):
            out.alpha_composite(a.resize((LARGE * S, HAUT * S), Image.NEAREST), (x, y + 14))
            out.alpha_composite(b.resize((LARGE * S, HAUT * S), Image.NEAREST), (x + LARGE * S + 2, y + 14))
            x += 2 * (LARGE * S + 4) + 6
        y += HAUT * S + 18
    out.save(os.path.join(dossier, "controle_guerriere_zones.png"))


def hsv(rgb, fn):
    h, s, v = colorsys.rgb_to_hsv(*[c / 255 for c in rgb])
    h, s, v = fn(h, s, v)
    return tuple(int(round(c * 255)) for c in colorsys.hsv_to_rgb(h % 1, max(0, min(1, s)), max(0, min(1, v))))


def tenue(cheveux, armure, jupe, dorure, gants=None, jambes=None, lame=None):
    """Une repeinte zone par zone, comme un jeu le ferait avec PxPack.zoned : la teinte de la zone, la valeur du pixel."""
    def peindre(z, rgb):
        cible = {CHEVEUX: cheveux, ARMURE: armure, JAMBES: jambes or armure, JUPE: jupe, DORURE: dorure, GANTS: gants,
                 LAME: lame, AU_DOS: lame}.get(z)
        if not cible:
            return rgb if z != AU_DOS else hsv(rgb, lambda h, s, v: (h, s, v * .62))
        if z in (LAME, AU_DOS):
            th, ts, tv = cible
            return hsv(rgb, lambda h, s, v: (th, ts * (1 - v * .55), v * tv * (.62 if z == AU_DOS else 1)))
        th, ts, tv = cible
        return hsv(rgb, lambda h, s, v: (th, ts if s > .05 or z in (ARMURE, JAMBES, GANTS) else s, v * tv))
    return peindre


def planche_proposition(dossier):
    tenues = [("pack", None),
              ("blonde, bleu", tenue((.12, .55, 1.35), (.6, .25, 1), (.62, .8, 1.3), (.13, .7, 1), lame=(.58, .8, 1))),
              ("noire, rouge", tenue((.75, .3, .45), (0, .1, .8), (0, .9, 1.4), (0, 0, .95), (0, .6, 1.2), lame=(0, .85, 1))),
              ("verte, bronze", tenue((.08, .7, .8), (.08, .45, 1), (.33, .7, 1.2), (.12, .2, 1.4))),
              ("argent, violet", tenue((0, 0, 1.6), (.6, .05, 1.2), (.78, .7, 1.5), (.55, .3, 1.5), (.75, .5, 1)))]
    S = 6
    vues = [(n, i, k) for n, i, k in [("warrior_idle", 0, 0), ("warrior_run", 0, 2), ("warrior_attack", 0, 3), ("warrior_attack", 0, 6)]]
    par_nom = {nom: (images, zz) for nom, images, zz in controle}
    W = 8 + len(vues) * (LARGE * S + 6)
    H = 8 + len(tenues) * (HAUT * S + 20)
    out = Image.new("RGBA", (W, H), (70, 84, 70, 255))
    d = ImageDraw.Draw(out)
    y = 8
    for titre, t in tenues:
        d.text((8, y), titre, fill=(255, 255, 255, 255))
        x = 8
        for nom, _, k in vues:
            images, zz = par_nom[nom]
            im = image_de(images[k], zz[k], t) if t else image_de(images[k])
            out.alpha_composite(im.resize((LARGE * S, HAUT * S), Image.NEAREST), (x, y + 14))
            x += LARGE * S + 6
        y += HAUT * S + 20
    out.save(os.path.join(dossier, "controle_guerriere_tenues.png"))


if __name__ == "__main__":
    main()
    if CONTROLE:
        os.makedirs(CONTROLE, exist_ok=True)
        planche_controle(CONTROLE)
        planche_proposition(CONTROLE)
        print("planches dans", CONTROLE)
