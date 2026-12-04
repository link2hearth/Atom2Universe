"""Les scènes composées du giga pack MutterPixel (sa liste du 23/11/2026, packs par thème) : un fond de la série
(decors_fonds.SERIE) pour le ciel et le lointain, puis des rangées d'objets du giga pack, chacune incrustée dans UNE
couche (le pied bien sous la ligne du chemin, qui le cache), et au bord du chemin les petits objets, au pas des
combattants.

Seuls les sprites vus de côté, à pied plat, sont pris (tri du 23/11 : pas de vue de dessus, pas d'isométrique, pas de
tuile de sol) ; une tuile de mur sert seulement de fond aux intérieurs (cachot, salle du trône, cuisine, égouts).
"""
import os

from PIL import Image

import decors_fonds as F
from decors_fonds import FIRE, CANDLE, LANTERN

_FILES = {}


def _norm(n):
    """Un nom de fichier sans casse ni ponctuation (les tirets et apostrophes des noms du pack varient)."""
    return "".join(c for c in n.lower() if c.isascii() and c.isalnum())


def _index():
    if not _FILES:
        for d in os.listdir(F.GIGA):
            if d[:3].isdigit():
                for r, _, fs in os.walk(os.path.join(F.GIGA, d)):
                    for f in fs:
                        if f.lower().endswith(".png"):
                            _FILES.setdefault((d[:3], _norm(os.path.splitext(f)[0])), os.path.relpath(os.path.join(r, f), F.GIGA))
    return _FILES


def path(pack, name):
    return _index()[(pack, _norm(name))]


def g(pack, name, scale=1.0):
    """Un sprite du pack [pack] (son nom de fichier sans .png), recadré, à l'échelle [scale]."""
    return F.giga(path(pack, name), scale)[0]


def anim(pack, name, scale=1.0):
    """Une animation « _stripN » du pack : ses images, recadrées ensemble."""
    return F.giga(path(pack, name), scale, strip=True)


def sheet(pack, name, scale=1.0, keep=None, min_px=40):
    """Les objets d'une planche (« Sheet ») ; [keep] : les rangs gardés (de gauche à droite, rangée par rangée)."""
    ps = F.pieces(path(pack, name), scale, min_px)
    return [ps[k] for k in keep] if keep is not None else ps


def back(key, idx):
    """Les couches [idx] du fond de la série [key] (le ciel d'abord), aux vitesses du lointain."""
    rels = next(r for k, r, *_ in F.SERIE if k == key)
    ims = F.prepared(key, rels)
    sel = [ims[k] for k in idx]
    return [(im, 0.0 if k == 0 else .01 + .04 * (k - 1) / max(1, len(sel) - 2)) for k, im in enumerate(sel)]


def wall(pack, name, rows=2 * F.BAND_TOP, tint=None, width=512):
    """Le mur d'un intérieur : la tuile [name] répétée sur toute la couche (le ciel de la bande prend sa couleur), telle
    quelle, à la finesse de l'ancienne couche fine (2) ; ses fenêtres et bannières (même finesse) y sont incrustées."""
    t = g(pack, name)
    if tint:
        t = F.mix(t, tint[0], tint[1])
    im = F.graded(Image.new("RGBA", (width, rows)), t.info["grain"])
    for y in range(rows - t.height, -t.height, -t.height):
        for x in range(0, width, t.width):
            im.paste(t, (x, y))
    return im


def tile(pack, name, box=(0, 0, 32, 16)):
    """Un sol tiré d'une tuile du pack (une bande de 16 lignes)."""
    return (Image.open(os.path.join(F.GIGA, path(pack, name))).convert("RGBA").crop(box), None)


def edge(objs, start=60, step=None, lights=None):
    """Les objets du bord du chemin, espacés le long de la période : [(images, x, lumière)]. [objs] : images ou listes
    d'images (animées) ; [lights] : {rang : (x ou None, y, portée, couleur)}."""
    lights = lights or {}
    step = step or (1300 // max(1, len(objs)))
    out = []
    for k, o in enumerate(objs):
        frames = o if isinstance(o, list) else [o]
        out.append((frames, start + k * step, lights.get(k)))
    return out


def light_top(frames, rad, col, dy=4):
    return (None, dy, rad, col)


# ---- les scènes -------------------------------------------------------------------------------------------------------
# Échelles : un pixel du pack = un pixel fin (la moitié d'un pixel de la bande). Loin (vitesse ~.1) : bâtiments
# d'environ 70 à 90 lignes fines, fondus dans l'air ; plus près (~.25) : 100 à 130 ; bord du chemin : 60 au plus.

def ecole(D):
    """L'école abandonnée : les petits bâtiments du campus (003) au loin, les épaves de voitures (002) devant, au bord
    du chemin les débris de la ville morte (183) et un feu de rue."""
    air = (120, 128, 120)
    camp = [g("003", "Campus_building_%d" % k, .8) for k in (1, 2, 3, 4)]
    dead = [g("043", "spr_tree_dead_%d" % k, .6) for k in (1, 2)]
    far = [camp[0], dead[0], camp[1], camp[2], dead[1], camp[3]]
    cars = [c for n in (1, 2, 3, 4, 5) for c in sheet("002", "SHEET_%d" % n, .9)]
    mid = cars[::3][:12]
    fire = anim("183", "street_fire_strip9", .8)
    props = edge([g("183", "Abandoned_bike", .7), g("183", "trash_bin_full", .9), fire, g("183", "Road_barrier", .8),
                  g("183", "Fire_hydrant", .9), g("183", "trash_bag", .9), g("183", "Road_Stop_Sign", .8),
                  g("183", "boxes", .9)], lights={2: (None, 30, 30, FIRE)})
    return F.compose(D, "ecole_abandonnee", 0, back("collines", [0, 1, 2]),
                     [(far, .08, .3, 30), (mid, .22, .1, 50)], props, F.CITY, air)


def tetes(D):
    """Les têtes de pierre (004) dans la lande, entre les menhirs et les tours magiques (117)."""
    air = (150, 160, 170)
    towers = [anim("117", "spr_magic_tower_%d_strip7" % k, .8)[0] for k in (1, 2, 3, 4)]
    heads = [g("004", n, .9) for n in ("Ancient_King_Head", "Moss_Covered_Stone_Head", "Forgotten_God_Head", "Cursed_Demon_Head")]
    rocks = sheet("093", "SHEET_4_LARGE_FOREST_ROCKS_BOULDERS", .7)
    mid = [heads[0], rocks[0], heads[1], rocks[1], heads[2], rocks[2], heads[3], rocks[3]]
    props = edge([g("117", "spr_tall_rock_%d" % k) for k in (1, 2, 3)] + anim_list("117", ["spr_long_grass_1_strip7", "spr_small_plant_1_strip7",
                  "spr_long_grass_2_strip7", "spr_small_plant_2_strip7"]) + [g("117", "spr_dark_flower_1")])
    return F.compose(D, "tetes_de_pierre", 3, back("lac_montagne", [0, 1, 2, 5]),
                     [(towers, .07, .35, 160), (mid, .2, .08, 60)], props, D.GRASS, air)


def anim_list(pack, names, scale=1.0):
    return [anim(pack, n, scale) for n in names]


def bois_vivant(D):
    """Le bois vivant : les arbres du pack 011 qui bougent au vent, au bord du chemin et plus loin, buissons à baies
    (090), champignons et fleurs (043), rochers (094)."""
    air = (150, 180, 170)
    far = [g("063", "spr_cozy_tree_%d" % k, 1.0) for k in range(1, 15)]
    mid = [g("043", "spr_tree_%d" % k, .55) for k in (1, 4, 2, 6, 3, 5, 11)]
    trees = [anim("011", "tree_%d_strip9" % k, .55) for k in (1, 7, 4, 13, 16, 10)]
    small = [g("090", "spr_bush_%d" % k, 1.4) for k in (13, 2, 14, 6)] + [g("043", n) for n in ("spr_mushrooms_1", "spr_flower_3")] + \
            [g("094", "spr_rock_%d" % k) for k in (2, 9)]
    objs = []
    for k in range(6):
        objs += [trees[k], small[k]]
    return F.compose(D, "bois_vivant", 1, back("bosquets", [0, 1, 2]), [(far, .1, .25, 4), (mid, .22, .08, 30)],
                     edge(objs, start=40, step=105), D.GRASS, air)


def automne(D):
    """La forêt d'automne : petits arbres roux (015), grands arbres de la planche 8 (014), fougères et souches."""
    air = (200, 150, 110)
    far = [g("015", "spr_Autumn_Tree_%d" % k, 1.2) for k in range(1, 17)]
    big = sheet("014", "Sheet_8_autumm_trees", .9)
    mid = [big[0], big[2], big[1], big[3]]
    nat = sheet("014", "Sheet_4_Autumn_Graveyard_Nature_Details", 1.0)
    props = edge(nat[:8:2] + [g("043", "spr_tree_stump_2", .6), g("043", "spr_mushrooms_1", .8)] + [g("043", "spr_tree_11", .35)])
    return F.compose(D, "foret_automne", 1, back("plaine", [0, 1]), [(far, .09, .25, 2), (mid, .22, .05, 120)], props,
                     D.GRASS, air)


def cimetiere(D):
    """Le cimetière d'automne : chapelle et manoir (014), grands arbres morts (109), grilles ; tombes et croix au bord
    du chemin, candélabres qui éclairent, tas de crânes (113)."""
    air = (70, 60, 90)
    bld = sheet("014", "Sheet_7_Autumn_buildings", .8)
    dead = sheet("109", "6 Large Dead Tree Sheet", .3)
    far = [bld[0], dead[0], dead[7], bld[1], dead[3], dead[10], g("035", "spr_church_1", 1.3), dead[5], dead[8], dead[11], dead[13]]
    mid = [dead[k] for k in (1, 6, 2, 9, 4, 12)]
    graves = sheet("014", "Sheet_5_Autumn_Gravestones", 1.0)
    big = sheet("109", "2_Tombstones & Graves_Sheet", .35)
    props = edge([graves[3], big[1], graves[12], g("113", "spr_skulls"), graves[20], big[5], graves[30], g("035", "spr_grave_stone_11", 1.2),
                  big[9], graves[41], g("045", "floor_candles"), graves[52]], lights={10: (None, 4, 20, CANDLE)})
    return F.compose(D, "cimetiere_automne", 5, back("deux_lunes", [0, 1]), [(far, .08, .3, 10), (mid, .2, .1, 70)], props,
                     D.FOREST_GROUND, air)


# Les remparts du pack 120 assemblés au pixel près (sa remarque du 03/12 : posés bout à bout, les pans laissaient de
# fins jours entre eux, leurs bords ont une colonne transparente ou un contour). Le pan crénelé (wall_3) se répète
# exactement tous les 44 pixels, de sa colonne 19 à sa colonne 106 : on en tire un ruban sans fin. Le pan à tour
# d'angle (wall_1) a, à droite de sa tour, ce même ruban, 17 lignes plus bas et décalé de 38 colonnes : posé à une
# abscisse qui vaut 38 modulo 44, il s'y fond (sa dernière colonne, un contour, est retirée). La porte se pose
# n'importe où, sur le ruban. Les tours et la porte descendent RAMPART_LOW lignes sous le pied du ruban.
RAMPART_RUN, RAMPART_PERIOD = 19, 44
RAMPART_TOWER_DY, RAMPART_TOWER_PHASE = 17, 38
RAMPART_LOW = 8
RAMPART_N = 42  # périodes du ruban : 1848 pixels, 462 pixels du jeu à la finesse 4
RAMPART_TOWERS = (2, 20, 31)  # les tours d'angle, au début de ces périodes
RAMPART_GATES = (560, 1580)  # les portes, à ces abscisses


def rampart():
    """La muraille entière, en une image (finesse 4) dont la largeur est un multiple de la période du ruban et de la
    finesse : elle se raccorde à elle-même au bout de sa période dans le jeu."""
    w3 = g("120", "spr_castle_wall_3", .5)
    w1 = g("120", "spr_castle_wall_1", .5)
    w1 = w1.crop((0, 0, w1.width - 1, w1.height))
    gate = g("120", "spr_castle_gate", .5)
    width = RAMPART_PERIOD * RAMPART_N
    top = max(RAMPART_TOWER_DY, gate.height - w3.height)  # le haut du ruban dans l'image
    out = Image.new("RGBA", (width, top + w3.height + RAMPART_LOW))
    for x in range(width):
        # La colonne x du ruban est la colonne 19 + (x - 19) mod 44 du pan.
        c = RAMPART_RUN + (x - RAMPART_RUN) % RAMPART_PERIOD
        out.alpha_composite(w3.crop((c, 0, c + 1, w3.height)), (x, top))
    for k in RAMPART_TOWERS:
        out.alpha_composite(w1, (k * RAMPART_PERIOD + RAMPART_TOWER_PHASE, top - RAMPART_TOWER_DY))
    for x in RAMPART_GATES:
        out.alpha_composite(gate, (x, top + w3.height - gate.height))
    return F.graded(out, 4)


def chateau(D):
    """Au pied du château (sa demande du 03/12 : des plans nets plutôt qu'une rangée au hasard), du plus loin au plus
    près, chacun plus fin et plus lent que le suivant (sans maisons
    devant les remparts : il les a retirées le 03/12) :
    - le château lui-même (le donjon du pack 120 ; sa première image seule : ses neuf images ne font flotter qu'un
      drapeau d'un pixel et pèseraient 400 Ko), finesse 4, seul, presque toujours en vue ;
    - les tours du château qui dépassent des remparts (tour du pack 120, à l'endroit et en miroir, tour de guet 122),
      finesse 4, tirées au sort ;
    - les remparts, finesse 4 : une muraille continue sans jointure (rampart), ses tours d'angle et ses deux portes ; elle
      cache le pied des tours et celui du château, dont on voit les deux étages ;
    - au bord du chemin, le campement des gardes (brasero, torches, caisses, mannequin, râteliers du pack 123)."""
    air = (150, 170, 200)
    s = D.Skin("pied_du_chateau", 0)
    sky = back("mont_vert", [0, 1, 2])
    s.sky = sky[0][0].getpixel((0, 0))[:3]
    for im, sp in sky:
        s.bg(im, im.height, 76, fine=True, speed=sp)

    def hazy(frames, k):
        return [F.mix(f, air, k) for f in frames]

    def left_at(frames, left):
        """Le milieu qui pose le bord gauche du dessin en [left] (pixels du jeu), comme l'outil le ramène."""
        k = frames[0].info["grain"]
        return left + -(-frames[0].width // k) / 2

    # Le château : un seul, au-dessus des remparts (pieds cachés derrière eux). Le nuage du fond défile à .05.
    keep = hazy(anim("120", "spr_castle_keep_strip9", .5)[:1], .28)
    s.put(keep, [left_at(keep, 150)], 64, fine=True, speed=.06, period=560, kind="free")

    # Les tours : leurs pieds sous le haut des remparts (à 44), leur sommet bien au-dessus.
    def flip(im):
        out = im.transpose(Image.FLIP_LEFT_RIGHT)
        out.info = dict(im.info)
        return out
    tower = g("120", "spr_castle_tower", .5)
    towers = {"tour": tower, "tour_m": flip(tower), "guet": g("122", "watch_towner", .5)}
    tspeed, items = .09, {}
    for n, im in towers.items():
        s.put(hazy([im], .22), [], 50, fine=True, speed=tspeed, period=876, kind="set")
        items[n] = (s.items[-1], -(-im.width // im.info["grain"]))

    def group(*members):
        right = max(dx + items[n][1] for n, dx in members)
        return (right, [(items[n][0], dx) for n, dx in members])
    s.sets.append((tspeed, 3, [group(("tour", 0)), group(("tour_m", 0)), group(("guet", 0)), group(("tour", 0), ("tour_m", 34)),
                               group(("guet", 0), ("tour_m", 26)), group(("tour", 0), ("guet", 30))]))

    # Les remparts : une seule image, juste à la finesse 4 (le château passe au-dessus d'eux), posée bout à bout.
    wall = hazy([rampart()], .15)
    s.put(wall, [left_at(wall, 0)], 66 + RAMPART_LOW // 4, fine=True, speed=.12, period=wall[0].width // 4, kind="free")

    pit = anim("120", "spr_fire_pit_strip9")
    torch = anim("120", "spr_small_torch_strip9")
    props = edge([g("123", "spr_lamp_post", .7), g("120", "spr_boxes_stack"), pit, g("120", "spr_training_dummy"), g("123", "Spr_Weapon_Rack", .6),
                  torch, g("120", "spr_cannon_balls"), g("120", "spr_target"), g("123", "spr_Shield_Stand", .7), g("120", "spr_hay"),
                  g("120", "spr_red_flag"), g("120", "spr_log_stack")],
                 lights={0: (None, 8, 30, LANTERN), 2: (None, 6, 26, FIRE), 5: (None, 3, 18, CANDLE)})
    for frames, x, light in props:
        F.near(s, frames, [x], 1400)
        if light:
            F.glow(s, frames, light)
    s.ground(D.CASTLE)
    return s


def interieur(D, key, home, wall_im, murals, mural_y, props, ground, sky_dark=.5):
    """Un intérieur : un mur au fond (lent : la salle a de la profondeur), ses fenêtres et bannières incrustées, puis
    les meubles au bord du chemin."""
    s = D.Skin(key, home)
    w = wall_im.copy()
    x = 80
    for m in murals:
        # Une incrustation n'est permise qu'à la même finesse : les pixels de chacun restent tels quels.
        assert m.info["grain"] == w.info["grain"], key
        # [mural_y] compte depuis le haut de l'ancien mur (FOND_H lignes) : le mur monte jusqu'à BAND_TOP depuis le 04/12.
        w.alpha_composite(m, (x - m.width // 2, mural_y + w.height - F.FOND_H - m.height))
        x += 512 // max(1, len(murals))
    s.sky = w.getpixel((0, 0))[:3]
    s.bg(w, w.height, 76, fine=True, speed=.6)
    for frames, x, light in props:
        F.near(s, frames, [x], 1400)
        if light:
            F.glow(s, frames, light)
    s.ground(ground)
    return s


def trone(D):
    """La salle du trône (023, 022) : mur de pierre, vitraux et bannières ; trône, statues, coffres d'or, chandeliers."""
    wl = wall("023", "castle_wall", tint=((40, 30, 50), .35))
    murals = [g("023", "big_castle_window"), g("023", "red_banner"), g("023", "castle_window"), g("023", "red_banner")]
    cand = anim("023", "candle_stand_strip9")
    fire = anim("023", "castle_fire_strip9")
    props = edge([cand, g("023", "royal_big_statue"), g("023", "coin_chest_1"), g("023", "Royal_throne", 1.2), cand, g("023", "Golden_Urn"),
                  fire, g("022", "royal_clock"), g("023", "swords"), g("023", "pink_flowers"), g("023", "royal_statue_2"), g("023", "coin_chest_3")],
                 lights={0: (None, 3, 22, CANDLE), 4: (None, 3, 22, CANDLE), 6: (None, 30, 34, FIRE)})
    return interieur(D, "salle_du_trone", 0, wl, murals, 110, props, D.CASTLE)


def cachot(D):
    """Le cachot (020) : murs moussus, soupirail et barreaux, chaînes ; cage, squelette, paille, torches."""
    wl = wall("020", "dungeon_wall_2", tint=((20, 24, 30), .45))
    murals = [g("020", "dungeon_cell_window"), g("020", "Hanging_chains"), g("020", "dungeon_bars"), g("020", "cob_webs")]
    torch = anim("020", "cell_wall_candle_strip9")
    props = edge([torch, g("020", "rock_pile"), g("020", "pile_of_strew"), g("020", "Skeleton_remains"), g("020", "bone_shelf"), torch,
                  g("020", "chain_unit"), g("020", "cell_barrel"), g("020", "cell_bed"), g("020", "bucket_of_water"), g("020", "old_chest"),
                  g("020", "pile_of_bones")], lights={0: (None, 3, 26, CANDLE), 5: (None, 3, 26, CANDLE)})
    return interieur(D, "cachot", 2, wl, murals, 100, props, D.CASTLE)


def cuisine(D):
    """Les cuisines du château (021) : fenêtres, outils et vivres pendus ; four, cheminée et sa marmite, tonneaux."""
    wl = wall("021", "castle_wall", tint=((60, 40, 30), .3))
    murals = [g("021", "kitchen_windows"), g("021", "Hanging_food"), g("021", "hanging_tools"), g("021", "kitchen_windows")]
    pot = anim("021", "cook_pot_strip9")
    props = edge([g("021", "bread_oven"), g("021", "barrel"), g("021", "Flour_sack"), pot, g("021", "food_unit"), g("021", "carrot_box"),
                  g("021", "long_table"), g("021", "small_stool"), g("021", "Basket_Planter"), g("021", "bucket_of_coal")],
                 lights={3: (None, 90, 34, FIRE)})
    return interieur(D, "cuisines", 0, wl, murals, 110, props, D.CASTLE)


def egouts(D):
    """Les égouts (070) : mur de briques suintant, bouches qui coulent et grilles qui gouttent, tonneaux toxiques."""
    wl = wall("020", "dungeon_wall_1", tint=((30, 60, 40), .45))
    s = D.Skin("egouts", 2)
    s.sky = wl.getpixel((0, 0))[:3]
    s.bg(wl, wl.height, 76, fine=True, speed=1.0)
    P = 1400
    # Sur le mur, à son pas : les bouches, grilles et ventilateurs (animés), accrochés à mi-hauteur.
    for name, x in (("spr_vent_strip13", 120), ("spr_vent_strip13", 820)):
        fr = anim("070", name)
        F.near(s, fr, [x], P, feet=40)
    objs = [g("070", "spr_green_barrel"), g("070", "spr_old_pips"), g("070", "spr_rubbish"), g("070", "spr_old_green_barrel"),
            g("070", "spr_old_pips"), g("070", "spr_bones_1"), g("070", "spr_trash_1"), g("070", "spr_green_barrel"), g("070", "spr_old_pips"),
            g("070", "spr_bones_3"), g("070", "spr_old_green_barrel"), g("070", "spr_trash_1"), g("070", "spr_rubbish"), g("070", "spr_bones_2")]
    for k, o in enumerate(objs):
        F.near(s, [o], [30 + k * 97], P)
    s.ground(D.CASTLE)
    return s


def plage(D):
    """La plage : la mer et ses navires au loin (119, posés sur l'eau), les postes de sauveteurs (028) ; au bord du
    chemin palmiers (130), châteaux de sable, rochers et jouets."""
    rels = next(r for k, r, *_ in F.SERIE if k == "falaise_mer")
    ims = F.prepared("falaise_mer", rels)
    sea = ims[2]
    a = sea.getchannel("A")
    firsts = [next((y for y in range(sea.height) if a.getpixel((x, y))), sea.height) for x in range(sea.width)]
    top = sorted(firsts)[len(firsts) // 2]
    # Le pack a un grand arbre devant la mer : on garde la plus longue suite de colonnes sans lui, en miroir.
    best, run, x0 = (0, 0), 0, 0
    for x, f in enumerate(firsts + [0]):
        if f >= top - 3:
            run += 1
            if run > best[1] - best[0]:
                best = (x - run + 1, x + 1)
        else:
            run = 0
    seg = sea.crop((best[0], 0, best[1], sea.height))
    sea = F.wide(seg, max(2, 2 * (900 // seg.width + 1)))
    s = D.Skin("bord_de_mer", 3)
    s.sky = ims[0].getpixel((0, 0))[:3]
    s.bg(ims[0], ims[0].height, 76, fine=True, speed=0.0)
    s.bg(ims[1], ims[1].height, 76, fine=True, speed=.01)
    s.bg(sea, sea.height, 76, fine=True, speed=.04)
    # Les navires sur l'eau, au pas de la mer, chacun tel quel à sa finesse (la mer a la sienne).
    k = sea.info["grain"]
    span = sea.width / k
    ships = [g("119", n, .3) for n in ("Medieval_Merchant_Ship", "Double_Masted_Merchant_Ship", "Medieval_Patrol_Ship")]
    F.put_free(s, [([sh], span * f) for sh, f in zip(ships, (1 / 6, 1 / 2, 5 / 6))], int(span), .04, (160, 190, 210), .35,
               feet=76 - (sea.height - top - 10) / k)
    palms = [g("130", "spr_PalmTree_%d" % k, 1.4) for k in range(1, 9)]
    F.row_props(s, palms[:7] + palms[:5], .18, gap=40)
    castles = sheet("028", "sand_castle_sheet", .5)
    rocks = sheet("028", "Beach_Rocks_Sheet", .45)
    objs = [g("130", "spr_PalmTree_9", 1.2), castles[0], rocks[1], castles[5], g("130", "spr_PalmTree_12", 1.2), rocks[2], castles[10], rocks[4]]
    for k, o in enumerate(objs):
        F.near(s, [o], [60 + k * 165], 1400)
    s.ground(D.SAND)
    return s


def ferme(D):
    """Le champ de maïs : maïs qui ondule (027, 046), épouvantail, sac de maïs, citrouilles et carottes ; vergers (129)
    et ferme (122) au loin."""
    air = (170, 200, 220)
    orchard = [g("129", n, 1.4) for n in ("spr_apple_tree", "spr_pear_tree", "spr_plum_tree", "spr_cherry_tree", "spr_orange_tree",
                                          "spr_green_apple_tree", "spr_PEACH_TREE")]
    far = orchard[:3] + [g("122", "Farmhouse", 1.05)] + orchard[3:] + [g("122", "Small_Cottage", 1.05)]
    corn = [anim("027", "Corn_Plant_%d_strip9" % k) for k in (1, 2, 3, 4, 6, 2, 1, 3)]
    objs = [corn[0], corn[1], g("027", "scarecrow", .8), corn[2], corn[3], g("046", "spr_bumpkin_3", .7), g("027", "corn_sack", .7), corn[4],
            corn[5], g("046", "spr_carrot_4"), corn[6], corn[7]]
    return F.compose(D, "champ_de_mais", 0, back("prairie_ciel", [0, 1, 2]), [(far, .1, .2, 8)], edge(objs, start=30, step=110),
                     D.GRASS, air)


def japon(D):
    """Le village japonais (111) sous les cerisiers en fleurs (024), devant la montagne enneigée."""
    air = (210, 200, 215)
    houses = [h for n in ("Sheet_1_Village_Core", "Sheet_2_Commerce", "Sheet_3_Culture", "Sheet_4_Residential") for h in sheet("111", n, .8)]
    cher = [g("024", "Spr_Cherry_Blossom_Tree_%d" % k, 1.3) for k in range(1, 16)]
    far = []
    for k, h in enumerate(houses):
        far += [h, cher[k % 15]] if k % 2 else [h]
    props = edge([g("024", "Spr_Cherry_Blossom_Tree_%d" % k, .9) for k in (4, 14, 15, 13)])
    return F.compose(D, "village_japonais", 4, back("pic_enneige", [0, 1]), [(far, .12, .2, 4)], props, D.GRASS, air)


def bourg(D, key, home, sheet_name, sky, idx, air, ground, lamp_k):
    """Le bourg médiéval (121, une saison) au loin, les maisons du 122 devant, lampadaires (123) au bord du chemin."""
    # Au loin à 0,42 de leur taille (plus fins que l'écran : ramenés), devant une fois et demie plus grands.
    far = sheet("121", sheet_name, .42)[::2]
    mid = sheet("121", sheet_name, .63)[1::2]
    props = edge([g("123", "spr_lamp_post", .8), g("123", "spr_barrels", .7), g("123", "spr_sacks", .7), g("123", "spr_lamp_post", .8),
                  g("123", "spr_boxes", .7), g("120", "spr_hay"), g("123", "spr_lamp_post", .8), g("123", "spr_banner", .8)],
                 lights={0: (None, 8, lamp_k, LANTERN), 3: (None, 8, lamp_k, LANTERN), 6: (None, 8, lamp_k, LANTERN)})
    return F.compose(D, key, home, back(sky, idx), [(far, .08, .25, 2), (mid, .2, .06, 70)], props, ground, air)


def ville_cosy(D):
    """La rue de la ville (058, sa parallaxe complète) : immeubles de face et petits arbres ; mobilier de rue (183)."""
    rel = lambda n: path("058", n)
    ims = []
    # Le ciel, tel quel ; les silhouettes de la ville (422 lignes utiles, plus fines que l'écran : ramenées).
    for n in ("spr_sky_day", "spr_skyline_3", "spr_skyline_1", "spr_skyline_2"):
        im = Image.open(os.path.join(F.GIGA, rel(n))).convert("RGBA")
        ims.append(F.background(im) if n == "spr_sky_day" else F.background(im, tall=422))
    bk = [(ims[0], 0.0), (ims[1], .02), (ims[2], .05), (ims[3], .09)]
    bld = [g("058", n) for n in ["spr_building_%d" % k for k in range(1, 10)] + ["spr_buiiding_10"] + ["spr_building_%d" % k for k in range(11, 15)]]
    mid = []
    for k, b in enumerate(bld):
        mid += [b, g("058", "spr_small_tree")] if k % 3 == 2 else [b]
    props = edge([g("183", "street_lamp", .8), g("183", "Fire_hydrant"), g("183", "Street_bench", .9), g("183", "VendingMachine"),
                  g("183", "street_lamp", .8), g("183", "trash_bin_nothing"), g("058", "spr_small_tree")],
                 lights={0: (None, 6, 30, LANTERN), 4: (None, 6, 30, LANTERN)})
    return F.compose(D, "rue_de_la_ville", 0, bk, [(mid, .2, 0, 2)], props, F.CITY)


def ville_morte(D):
    """La ville morte (183) : épaves (002, 183), arbres morts, feux de rue, poubelles et panneaux."""
    air = (120, 90, 80)
    cars = [c for n in (3, 4, 5) for c in sheet("002", "SHEET_%d" % n, .9)]
    mid = [g("183", "Abandoned_Police_Car"), g("183", "old_dead_tree"), cars[0], cars[5], g("183", "Abandoned_Taxi"), g("183", "Rusted_bus_shelter"),
           cars[10], g("183", "old_dead_tree"), g("183", "Abandoned_Sedan"), cars[14]]
    fire = anim("183", "street_fire_strip9", .8)
    props = edge([g("183", "Traffic_light"), g("183", "trash_bag"), g("183", "Dumpster", .9), g("183", "Road_barrier", .8),
                  fire, g("183", "trash_bin_full"), g("183", "Road_Stop_Sign", .8)],
                 lights={4: (None, 30, 30, FIRE)})
    return F.compose(D, "ville_morte", 5, back("ville_rouge", [0, 1, 2, 3]), [(mid, .22, .08, 30)], props, F.CITY, air)


def cyber(D):
    """La ville cyberpunk (071) : tours et galeries au néon, la nuit."""
    air = (60, 30, 90)
    blds = [b for n in (1, 2, 3, 4, 6) for b in sheet("071", "Sheet_%d" % n, .9)]
    blds = blds[:6] + [g("071", "Sheet_5", .7)] + blds[6:12] + [g("071", "Sheet_7", .6)] + blds[12:]
    props = edge([g("183", "street_lamp", .8), g("183", "VendingMachine"), g("183", "Traffic_light"), g("183", "street_lamp", .8),
                  g("183", "trash_bin_nothing")], lights={0: (None, 6, 30, LANTERN), 3: (None, 6, 30, LANTERN)})
    return F.compose(D, "ville_cyber", 5, back("ville_violette", [0, 1, 2]), [(blds, .14, .1, 4)], props, F.CITY, air)


# Le train de la gare (sa demande du 04/12/2026 : « un vrai train qui passe ») : sur sa voie, au plan .2, la locomotive
# fumante, son tender, puis de 8 à 16 wagons tirés au sort parmi quatre (12 en moyenne), dans un sens ou dans l'autre, à TRAIN_PACE
# pixels du jeu par seconde ; ensuite la voie reste vide au moins une minute (RpgArt.Train, RpgScene.train).
TRAIN_PACE = 40.0
TRAIN_PAUSE = 60.0
# Les pieds du train et de sa voie, en pixels du jeu : les roues posées sur le rail (la ligne du haut de la voie).
TRAIN_FEET = 66
RAIL_FEET = 68


def rail(grain=3, ties=8):
    """La voie vue de côté (le pack ne l'a que vue de dessus) : un rail d'acier d'un pixel du jeu, ses traverses de bois
    dessous, une tous les [ties] pixels ; trois pixels de haut, dessinée à la finesse [grain]. Elle se répète en largeur."""
    w, h = 4 * ties * grain, 3 * grain
    im = Image.new("RGBA", (w, h))
    px = im.load()
    for x in range(w):
        px[x, 0] = (168, 166, 170, 255)
        for y in range(1, grain):
            px[x, y] = (88, 86, 96, 255)
        px[x, grain] = (52, 44, 44, 255)  # l'ombre du rail sur les traverses
    for t in range(0, w, ties * grain):
        for x in range(t + 2, t + 2 + 3 * grain):
            for y in range(grain + 1, h):
                px[x % w, y] = (104, 70, 46, 255) if y < h - 2 else (70, 46, 32, 255)
    return F.graded(im, grain)


def train(air):
    """Ce qui pose le train de la gare sur une scène (avant le sol) : la voie, puis la locomotive, le tender et les wagons."""
    def put(s):
        way = rail()
        s.put([way], [way.width / 6], RAIL_FEET, fine=True, speed=.2, period=way.width // 3, kind="free")
        loco = [F.mix(f, air, .05) for f in anim("098", "Steam_Locomotive_strip9", .6)]
        tender = [F.mix(g("098", "Coal_Tender", .6), air, .05)]
        # Sans le wagon-prison ni le wagon blindé : le pack les dessine plus grands que les autres (24 % plus longs, un
        # cinquième plus hauts), ils dépassaient de la ligne du train (sa remarque du 04/12). Le charbon reste seulement
        # juste derrière la locomotive (sa demande).
        cars = [[F.mix(g("098", n, .6), air, .05)] for n in ("Passenger_Carriage", "Mail_Car", "Luxury_Passenger", "Cargo_Wagon")]
        s.put(loco, [0], TRAIN_FEET, fine=True, speed=.2, period=1000, fps=8.0, kind="train")
        for c in [tender] + cars:
            s.put(c, [], TRAIN_FEET, fine=True, speed=.2, period=1000, fps=0.0, kind="train")
        s.train = dict(loco=loco, lead=[tender], cars=cars, min=8, max=16, pace=TRAIN_PACE, pause=TRAIN_PAUSE)
    return put


def gare(D):
    """La gare de la frontière (098) : gare, guichet, château d'eau ; un train passe de loin en loin ; cactus et touffes sèches."""
    air = (220, 180, 140)
    far = [g("098", n, .7) for n in ("Signal_House", "Train_Station", "water_tower", "Ticket_Office_1", "Engine_Shed")]
    props = edge([g("098", "Cactus"), g("098", "dead_grass"), g("098", "rock", .8), g("098", "Cactus_2"), g("098", "dead_grass"),
                  g("098", "Cactus")])
    return F.compose(D, "gare_frontiere", 3, back("canyon", [0, 1, 2]), [(far, .08, .25, 110)], props, D.SAND, air, extra=train(air))


def desert(D):
    """L'oasis : arbres du désert, cactus et rochers (077)."""
    air = (230, 190, 170)
    trees = sheet("077", "Sheet 2 – Desert Trees", .9)
    rocks = sheet("077", "Sheet 3 – Desert Rocks & Stones", 1.0)
    plants = sheet("077", "Sheet 1 – Desert Plants & Cacti", 1.0)
    far = [trees[0], rocks[0], trees[2], trees[1], rocks[3], trees[3], rocks[5]]
    props = edge([plants[k] for k in (0, 3, 6, 9, 12, 15)] + [rocks[k] for k in (8, 11)])
    return F.compose(D, "oasis", 3, back("dunes_roses", [0, 1, 2, 3, 5]), [(far, .15, .15, 60)], props, D.SAND, air)


def glace(D):
    """Le village gelé (099) : petites maisons enneigées et tours de glace, statues et stèles givrées."""
    air = (190, 210, 235)
    bl = sheet("099", "sheet 3 Small Frozen Buildings", .8) * 2
    towers = sheet("099", "Sheet 5 FROZEN MEDIEVAL TOWER", .75)
    deco = sheet("099", "sheet 6 ruins decorations", .9)
    far = [bl[0], bl[1], towers[0], bl[2], bl[3], bl[4], towers[1], bl[5], bl[6], bl[7]]
    props = edge([d for d in deco if d.height > d.width * 1.4][:8])
    return F.compose(D, "village_gele", 4, back("montagne_nuit", [0, 1]), [(far, .12, .2, 6)], props, D.SNOW, air)


def ville_fantome(D):
    """La ville fantôme (100) : maisons abandonnées, auberge et taverne hantées, arbres morts ; tombes, puits,
    citrouilles et bougies."""
    air = (90, 70, 100)
    far = [g("100", n, .8) for n in ("Abandoned_Cottage", "GHOST_TOWN_INN_1", "Abandoned_Cottage_2", "HAUNTED_TAVERN", "Abandoned_Cottage_3",
                                      "Abandoned_Cottage_4")]
    mid = [g("100", "dead_tree_%d" % k) for k in (1, 2, 3, 4)]
    props = edge([g("100", "old_gravestone_1"), g("100", "carved_pumpkin_1"), g("100", "Old_town_well"), g("100", "Candle"),
                  g("100", "old_fence"), g("100", "old_gravestone_6"), g("100", "carved_pumpkin_3"), g("100", "old_bench"), g("100", "Pile_of_skulls"),
                  g("100", "dead_grass_3"), g("100", "old_gravestone_4")],
                 lights={1: (None, 16, 16, CANDLE), 3: (None, 3, 16, CANDLE), 6: (None, 16, 16, CANDLE)})
    return F.compose(D, "ville_fantome", 5, back("lune_rousse", [0, 1, 3]), [(far, .09, .3, 8), (mid, .2, .08, 200)], props,
                     D.FOREST_GROUND, air)


def village_foret(D):
    """Le village de la forêt (095, 030) : maisons et chalets de face entre les petits arbres (063) ; buissons (090)."""
    air = (170, 200, 180)
    houses = [h for n in ("Sheet 1 – Essential Forest Buildings", "Sheet 3 – Forest Village Services", "Sheet 4 – Forest Craft Buildings")
              for h in sheet("095", n, .8)]
    cabins = sheet("030", "Sheet_1_Cabins", .8) + sheet("030", "Sheet_3_Cabins", .8)
    trees = [g("063", "spr_cozy_tree_%d" % k, 1.2) for k in range(1, 15)]
    far = []
    for k, h in enumerate(houses + cabins):
        far += [h, trees[k % 14]]
    props = edge([g("090", "spr_bush_%d" % k, 1.4) for k in (1, 13, 5, 14, 8)] + [g("094", "spr_rock_12", .8), g("043", "spr_flower_3", .8)])
    return F.compose(D, "village_foret", 1, back("allee_bouleaux", [0, 1, 2]), [(far, .12, .15, 2)], props, D.GRASS, air)


def mages(D):
    """Le quartier des mages (180) : maisons de mage, labo d'alchimie, observatoire ; arbres et champignons magiques
    animés (117) au bord du chemin."""
    air = (80, 70, 130)
    far = [g("180", "spr_wizard_house_%d" % k, .8) for k in range(1, 12)]
    far.insert(4, g("180", "Spr_Magical_Observatory", .7))
    far.insert(9, g("180", "Spr_Alchemy_Laboratory", .8))
    mag = [anim("117", n) for n in ("spr_magic_tree_1_strip7", "spr_mushroom_1_strip7", "spr_magic_tree_5_strip7", "spr_mushroom_3_strip7",
                                     "spr_magic_tree_9_strip7", "spr_mushroom_2_strip7")]
    props = edge(mag + [g("117", "spr_dark_bush_1"), g("117", "spr_dark_flower_1")], start=60, step=160)
    return F.compose(D, "quartier_des_mages", 5, back("foret_lune", [0, 1, 2, 3]), [(far, .1, .2, 4)], props, D.FOREST_GROUND, air)


def arbres_geants(D):
    """Les arbres géants (101) : au loin, entre les rochers moussus ; souches et bûches au bord du chemin."""
    air = (150, 190, 170)
    big = [g("101", "big_tree_%d" % k, .68) for k in (1, 5, 3, 10, 7, 12, 9, 15, 2, 4, 6, 8, 11, 13, 16)]
    props = edge([g("043", "spr_tree_log_2", .7), g("043", "spr_tree_stump_1", .6), g("043", "spr_mushrooms_1"), g("043", "spr_rock_2", .7),
                  g("043", "spr_flower_3", .8), g("043", "spr_bush_3", .7)])
    return F.compose(D, "arbres_geants", 1, back("foret_profonde", [0, 1, 2, 3]), [(big, .16, .1, 30, 14)], props, D.FOREST_GROUND, air)


def bluish(im):
    """Un morceau de planche surtout bleu (un cristal, pas un arbre mort)."""
    px = [p for p in im.getdata() if p[3]]
    return sum(p[2] - p[0] for p in px) / max(1, len(px)) > 25


def foret_sombre(D):
    """La forêt sombre (073) et ses grands arbres morts (109)."""
    air = (50, 40, 60)
    small = [g("073", "spr_dark_tree_%d" % k, 1.6) for k in range(1, 17)]
    dead = sheet("109", "6 Large Dead Tree Sheet", .32)
    dead = [d for d in dead if not bluish(d)]
    mid = dead[:7]
    props = edge([g("073", "spr_dark_tree_%d" % k, .9) for k in (3, 8, 12)] + [g("117", "spr_dark_bush_1"), g("117", "spr_dark_flower_1"),
                  g("100", "dead_grass_2"), g("100", "small_rock_2")])
    return F.compose(D, "foret_noire", 5, back("foret_lune", [0, 1, 2]), [(small, .1, .25, 0), (mid, .2, .08, 120)], props,
                     D.FOREST_GROUND, air)


def antre_sorciere(D):
    """L'antre de la sorcière (179, 074) : mur sombre ; cheminée, chaudron, boule de cristal, bibliothèque, autels et
    braseros."""
    wl = wall("020", "dungeon_wall_1", tint=((40, 20, 50), .5))
    fire = anim("179", "spr_fire_strip5", .55)
    candle = anim("179", "spr_candle_strip3")
    altar = anim("074", "Large_stone_altar_strip5", .8)
    brazier = anim("074", "fire_strip5", .8)
    props = edge([fire, g("179", "spr_cauldron", .5), g("179", "spr_magic_ball", .7), candle, g("179", "spr_book_case", .45), altar,
                  g("074", "Gargoyle_statue"), brazier, g("074", "pile_of_skulls"), g("179", "spr_witch_table", .45), candle, g("074", "Hooded_cult_statue")],
                 lights={0: (None, 60, 34, FIRE), 3: (None, 4, 18, CANDLE), 7: (None, 10, 26, FIRE), 10: (None, 4, 18, CANDLE)})
    return interieur(D, "antre_sorciere", 5, wl, [], 0, props, D.CASTLE)


# clé, fonction, monde (0 Prairie, 1 Forêt, 2 Grotte, 3 Désert, 4 Glace, 5 Enfers), nom anglais, nom français.
SCENES = [
    ("ecole_abandonnee", ecole, "Abandoned school", "École abandonnée"),
    ("tetes_de_pierre", tetes, "Stone heads", "Têtes de pierre"),
    ("bois_vivant", bois_vivant, "Living wood", "Bois vivant"),
    ("foret_automne", automne, "Autumn forest", "Forêt d\\'automne"),
    ("cimetiere_automne", cimetiere, "Autumn graveyard", "Cimetière d\\'automne"),
    ("pied_du_chateau", chateau, "Castle grounds", "Au pied du château"),
    ("salle_du_trone", trone, "Throne room", "Salle du trône"),
    ("cachot", cachot, "Dungeon cell", "Cachot"),
    ("cuisines", cuisine, "Castle kitchen", "Cuisines du château"),
    ("egouts", egouts, "Sewers", "Égouts"),
    ("bord_de_mer", plage, "Seaside", "Bord de mer"),
    ("champ_de_mais", ferme, "Cornfield", "Champ de maïs"),
    ("village_japonais", japon, "Blossom village", "Village des cerisiers"),
    ("bourg_jour", lambda D: bourg(D, "bourg_jour", 0, "Large_City_Buildings", "collines", [0, 1, 2], (180, 200, 220), D.GRASS, 0), "Market town",
     "Bourg"),
    ("bourg_nuit", lambda D: bourg(D, "bourg_nuit", 2, "Large_City_Buildings_Night", "ville_nuit", [0, 1], (40, 40, 80), F.CITY, 34), "Town at night",
     "Bourg de nuit"),
    ("bourg_neige", lambda D: bourg(D, "bourg_neige", 4, "Large_City_Buildings_Snowy", "montagne_nuit", [0, 1], (190, 200, 230), D.SNOW, 30),
     "Snowy town", "Bourg sous la neige"),
    ("rue_de_la_ville", ville_cosy, "City street", "Rue de la ville"),
    ("ville_morte", ville_morte, "Dead city", "Ville morte"),
    ("ville_cyber", cyber, "Cyber city", "Ville cyber"),
    ("gare_frontiere", gare, "Frontier station", "Gare de la frontière"),
    ("oasis", desert, "Oasis", "Oasis"),
    ("village_gele", glace, "Frozen village", "Village gelé"),
    ("ville_fantome", ville_fantome, "Ghost town", "Ville fantôme"),
    ("village_foret", village_foret, "Forest village", "Village de la forêt"),
    ("quartier_des_mages", mages, "Wizard quarter", "Quartier des mages"),
    ("arbres_geants", arbres_geants, "Giant trees", "Arbres géants"),
    ("foret_noire", foret_sombre, "Black forest", "Forêt noire"),
    ("antre_sorciere", antre_sorciere, "Witch\\'s den", "Antre de la sorcière"),
]
