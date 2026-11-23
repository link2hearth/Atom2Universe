"""Les personnages des packs Foozle (CC0) et le « Skeleton enemy » (CC0), rangés dans la bibliothèque pixel pour
l'Aventure : l'étage spécial des critters (souris et « Critters » 1 à 3) et le squelette. Le mage au chapeau
pointu du pack est écarté (sa demande du 23/11).

    python -I tools/pixel/convertir_foozle.py "<dossier Foozle CC0>" "<dossier Skeleton enemy>" "<dossier des aperçus>" [--ecrire]

Sans --ecrire : seulement les aperçus (un GIF par personnage, toutes ses animations nommées, notre héros à côté pour
juger la taille) et LISTE.txt. Avec --ecrire, écrit aussi :
    personnages/foozle.txt        fz_<perso>_<animation>, chaque perso dans un cadre commun, ancré aux pieds ;
    personnages/squelette.txt     sq_<animation> ;
    effets/foozle_effets.txt      poussières, vagues, explosions, potions, flèches, lances…

Les personnages gardent le sens du pack (tous regardent à droite). Le jeu retourne un dessin
sans rien coûter. Le découpage vient des fichiers Aseprite du pack (nombre d'images de chaque bande) ; une animation
dont la case n'a pas la taille de celle du repos est recalée sur le repos (sol commun, corps superposé au mieux).
"""
import glob
import os
import struct
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pxpack  # noqa: E402

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
BG = (34, 38, 52, 255)
try:
    FONT = ImageFont.truetype("arial.ttf", 13)
    SMALL = ImageFont.truetype("arial.ttf", 11)
except OSError:
    FONT = SMALL = ImageFont.load_default()

# Chaque personnage : clé, nom lisible, dossier dans le pack, et ses animations (nom de fichier → nom dans le jeu).
S = "Foozle_2DC0022_RealmOfCritters_Mouse_Pixel_Art/Mouse/"
P1 = "Foozle_2DC0023_Critters_EnemyPack1_Pixel_Art/"
P2 = "Foozle_2DC0025_Critters_EnemyPack2_Pixel_Art/"
P3 = "Foozle_2DC0026_Critters_EnemyPack3_Pixel_Art/"


def critter(folder, prefix, anims):
    return [(anim, folder + prefix + " " + f + ".png") for anim, f in anims]


PERSOS = [
    ("souris", "Souris aventurière", critter(S + "Spritesheet/", "Player", [
        ("idle", "Idle"), ("run", "Run"), ("attack", "Light Attack 1"), ("attack2", "Light Attack 2"),
        ("attack3", "Light Attack 3"), ("heavy", "Heavy Attack"), ("hurt", "Hurt"), ("death", "Death"),
        ("jump", "Jump"), ("doublejump", "Double Jump"), ("edgegrab", "Edge Grab"), ("dash", "Light Dash"),
        ("wallslide", "Wall Slide")]) + critter(S + "Spritesheet_Extended/", "Player", [
        ("airattack", "Air attack Light"), ("airspin", "Air attack spin"), ("attackdown", "Attack Down"),
        ("overhead", "Attack Overhead"), ("fall", "Falling"), ("land", "Land"), ("float", "Slow Float")])),
    ("chef", "Chef des rats (boss du pack 1)", critter(P1 + "Boss/Spritesheets/", "Boss", [
        ("idle", "Idle"), ("run", "Run"), ("attack", "Attack 01"), ("attack2", "Attack 02"), ("attack3", "Attack 03"),
        ("hurt", "Hurt"), ("death", "Death"), ("jump", "Jump")])),
    ("elite", "Élite", critter(P1 + "Elite/Spritesheet/", "Elite", [
        ("idle", "Idle"), ("run", "Run"), ("attack", "Attack"), ("hurt", "Hurt"), ("death", "Death"), ("jump", "Jump")])),
    ("garde", "Garde", critter(P1 + "Guard/Spritesheets/", "Guard", [
        ("idle", "Idle"), ("run", "Run"), ("attack", "Attack"), ("hurt", "Hurt"), ("death", "Death"), ("jump", "Jump")])),
    ("ratcher", "Ratcher", critter(P1 + "Ratcher/Spritesheets/", "Ratcher", [
        ("idle", "Idle"), ("run", "Run"), ("attack", "Attack"), ("hurt", "Hurt"), ("death", "Death"), ("jump", "Jump")])),
    ("commandant", "Commandant", critter(P2 + "Commander/Spritesheets/", "Commander", [
        ("idle", "Idle"), ("run", "Run"), ("attack", "Attack 01"), ("attack2", "Attack 02"), ("attack3", "Attack 03"),
        ("hurt", "Hurt"), ("death", "Death"), ("jump", "Jump")])),
    ("grognard", "Grognard au bouclier", critter(P2 + "Grunt/Spritesheets/", "Grunt", [
        ("idle", "Idle"), ("run", "Run"), ("attack", "Attack"), ("block", "Shield Block"), ("hurt", "Hurt"),
        ("death", "Death"), ("jump", "Jump")])),
    ("gardien", "Gardien", critter(P2 + "Guardian/Spritesheet/", "Guardian", [
        ("idle", "Idle"), ("walk", "Walk"), ("attack", "Attack"), ("hurt", "Hurt"), ("death", "Death"), ("jump", "Jump")])),
    ("potions", "Maître des potions", critter(P2 + "Potionmaster/Spritesheets/", "Potionmaster", [
        ("idle", "Idle"), ("run", "Run"), ("attack", "Attack throw"), ("attack2", "Attack tongue"), ("hurt", "Hurt"),
        ("death", "Death"), ("jump", "Jump")])),
    ("poissonchat", "Guerrier poisson-chat", critter(P3 + "Catfish Warrior/PNGs/", "Catfish Warrior", [
        ("idle", "Idle"), ("run", "Run"), ("attack", "Attack 01"), ("attack2", "Attack 02"), ("hurt", "Hurt"),
        ("death", "Death"), ("jump", "Jump")])),
    ("triton", "Triton à la fronde", critter(P3 + "Newt Slinger/PNGs/", "Newt Slinger", [
        ("idle", "Idle"), ("run", "Run"), ("attack", "Attack"), ("hurt", "Hurt"), ("death", "Death"), ("jump", "Jump")])),
    ("roitortue", "Roi tortue", critter(P3 + "Turtle King/PNGs/", "Turtle King", [
        ("idle", "Idle"), ("walk", "Walk"), ("attack", "Attack 01"), ("attack2", "Attack 02"), ("attack3", "Attack 03"),
        ("hurt", "Hurt"), ("death", "Death"), ("jump", "Jump")])),
    ("belette", "Belette pêcheuse", critter(P3 + "Weasel Fisherman/PNGs/", "Weasel Fisherman", [
        ("idle", "Idle"), ("run", "Run"), ("attack", "Attack"), ("hurt", "Hurt"), ("death", "Death"), ("jump", "Jump")])),
]

# Le sens : vérifié sur les planches, tous les personnages (et le squelette) regardent à droite dans le pack.
# Leur « touché » commence par une image toute rouge : c'est le dessin du pack.

# Les effets et projectiles des mêmes packs : nom dans le jeu → fichier.
X1 = "Foozle_2DC0022_RealmOfCritters_Mouse_Pixel_Art/Effects/Spritesheets/"
EFFETS = [
    ("fz_poussiere", X1 + "Run Kick Dirt.png"), ("fz_poussiere_blanche", X1 + "Run Kick Dirt White.png"),
    ("fz_poussiere_forte", X1 + "Heavy Run Kick Dirt.png"), ("fz_poussiere_forte_blanche", X1 + "Heavy Run Kick Dirt White.png"),
    ("fz_atterrissage", X1 + "Land Effect Small.png"), ("fz_atterrissage_fort", X1 + "Land Effect Big.png"),
    ("fz_bouffee", X1 + "Small Puff 01.png"), ("fz_bouffee2", X1 + "Small Puff 02.png"),
    ("fz_vague", X1 + "Wave Small.png"), ("fz_vague_forte", X1 + "Wave Big.png"),
    ("fz_explosion", P2 + "Effects/PNGs/Explosion 01.png"), ("fz_explosion2", P2 + "Effects/PNGs/Explosion 02.png"),
    ("fz_explosion_crane", P2 + "Effects/PNGs/Skull Explosion.png"),
    ("fz_poison", P2 + "Effects/PNGs/Poison Explosion.png"), ("fz_poison2", P2 + "Effects/PNGs/Poison Explosion 02.png"),
    ("fz_potion_verte", P2 + "Effects/PNGs/Green Potion.png"), ("fz_potion_rouge", P2 + "Effects/PNGs/Red Potion.png"),
    ("fz_fleche", [P2 + "Projectiles/PNGs/Arrow1.png", P2 + "Projectiles/PNGs/Arrow2.png"]),
    ("fz_fiole", [P2 + "Projectiles/PNGs/Potion%d.png" % k for k in (1, 2, 3, 4)]),
    ("fz_bille", P3 + "Projectile/PNGs/Sling Ball.png"),
    ("fz_lance", [P3 + "Projectile/PNGs/Spear Pose %d.png" % k for k in (0, 1, 2)]),
    ("fz_trident", [P3 + "Projectile/PNGs/Trident Pose %d.png" % k for k in (0, 1, 2)]),
]


def ase_count(png):
    """Le nombre d'images de la bande [png], lu dans le fichier Aseprite du même nom (dans le dossier ou un voisin)."""
    stem = os.path.basename(png)[:-4].replace(" - spritesheet", "").replace(" - Spritesheet", "")
    here = os.path.dirname(png)
    for d in (here, os.path.join(os.path.dirname(here), "Aseprite"), os.path.join(os.path.dirname(here), "Aseprite_Extended")):
        for ext in (".aseprite", ".ase"):
            p = os.path.join(d, stem + ext)
            if os.path.exists(p):
                return struct.unpack_from("<IHH", open(p, "rb").read(16), 0)[2]
    return None


def cut(png):
    """Les images d'une bande, de gauche à droite."""
    im = Image.open(png).convert("RGBA")
    n = ase_count(png)
    if n is None or im.width % n:
        n = im.width // im.height if im.width % im.height == 0 else 1
    w = im.width // n
    return [im.crop((k * w, 0, (k + 1) * w, im.height)) for k in range(n)]


def mask(f):
    return f.getchannel("A").point(lambda a: 255 if a > 8 else 0)


def ground(f):
    b = mask(f).getbbox()
    return b[3] if b else f.height


def offset(ref, f):
    """Où poser [f] pour que son corps tombe sur celui de [ref] : sol commun, puis le décalage de côté qui fait se
    recouvrir le plus de pixels."""
    dy = ground(ref) - ground(f)
    rm = mask(ref)
    best, bdx = -1, 0
    fm = mask(f)
    for dx in range(-f.width, ref.width + 1):
        c = Image.new("L", ref.size)
        c.paste(fm, (dx, dy))
        s = ImageChops.multiply(c, rm).histogram()[255]
        if s > best:
            best, bdx = s, dx
    return bdx, dy


def load(pack, anims):
    """Les animations d'un personnage, toutes posées dans un même cadre ; rend ({anim: images}, (pied x, pied y))."""
    raw = [(a, cut(os.path.join(pack, f))) for a, f in anims]
    ref = raw[0][1][0]
    placed = []
    for a, frames in raw:
        dx, dy = (0, 0) if frames[0].size == ref.size else offset(ref, frames[0])
        placed.append((a, frames, dx, dy))
    x0 = min(dx for _, _, dx, _ in placed); y0 = min(dy for _, _, _, dy in placed)
    x1 = max(dx + fr[0].width for _, fr, dx, _ in placed); y1 = max(dy + fr[0].height for _, fr, _, dy in placed)
    out = {}
    for a, frames, dx, dy in placed:
        out[a] = []
        for f in frames:
            c = Image.new("RGBA", (x1 - x0, y1 - y0))
            c.paste(f, (dx - x0, dy - y0))
            out[a].append(c)
    box = box_of([f for fs in out.values() for f in fs])
    out = {a: [f.crop(box) for f in fs] for a, fs in out.items()}
    rest = box_of(out["idle"])
    return out, (feet_x(out["idle"], rest[3]), rest[3])


def feet_x(frames, bottom, rows=4):
    """Le milieu des pieds au repos (les [rows] dernières lignes), pas celui de la silhouette : une arme tendue ne
    décale pas le personnage (sa remarque du 23/11 : « ils devraient être calés par rapport à leurs pieds »)."""
    xs = []
    for f in frames:
        m = mask(f).load()
        for y in range(max(0, bottom - rows), bottom):
            xs += [x for x in range(f.width) if m[x, y]]
    return (min(xs) + max(xs)) // 2


def box_of(frames):
    b = None
    for f in frames:
        s = mask(f).getbbox()
        if s:
            b = s if b is None else (min(b[0], s[0]), min(b[1], s[1]), max(b[2], s[2]), max(b[3], s[3]))
    return b


def hero():
    """Notre héros des « Nouveaux dessins », au repos, tourné vers la droite : pour juger les tailles."""
    D = dict(pxpack.read(os.path.join(REPO, "app/src/main/assets/pixel/personnages/gandalf_heros.txt")))
    f = None
    for layer in ("m_skin", "m_pants", "m_mail", "m_boots", "m_hair0", "m_sword"):
        img = D["gh_%s_idle" % layer][0]
        f = Image.new("RGBA", img.size, (0, 0, 0, 0)) if f is None else f
        f.alpha_composite(img)
    return f.crop(f.getbbox())


def gif(name, anims, foot, path, s=3):
    """Un GIF : le héros puis le personnage, qui enchaîne toutes ses animations, chacune deux fois, avec son nom."""
    h = hero()
    w, hh = next(iter(anims.values()))[0].size
    W = 30 + h.width * s + 30 + w * s + 30
    H = 40 + max(hh, h.height) * s + 30
    gy = H - 30
    pages, times = [], []
    for a, fs in anims.items():
        for rep in range(2):
            for i, f in enumerate(fs):
                p = Image.new("RGBA", (max(W, 420), H), BG)
                d = ImageDraw.Draw(p)
                d.text((8, 6), "%s  —  %s  (%d images)" % (name, a, len(fs)), font=FONT, fill=(255, 238, 190))
                d.line((10, gy, p.width - 10, gy), fill=(78, 92, 84))
                p.alpha_composite(h.resize((h.width * s, h.height * s), Image.NEAREST), (30, gy - h.height * s))
                big = f.resize((w * s, hh * s), Image.NEAREST)
                p.alpha_composite(big, (30 + h.width * s + 30 + (w * s) // 2 - foot[0] * s, gy - foot[1] * s))
                d.text((30, gy + 6), "notre héros", font=SMALL, fill=(170, 180, 170))
                pages.append(p.convert("RGB").quantize(colors=255, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE))
                times.append(100)
    times[-1] = 600
    pages[0].save(path, save_all=True, append_images=pages[1:], duration=times, loop=0, disposal=1)


def skeleton(folder):
    """Le squelette : une grille de 64 × 64, une rangée par animation. Les rangées ne suivent pas l'ordre des
    étiquettes du fichier Aseprite : attaque, mort, marche, repos, touché (vu sur la planche)."""
    im = Image.open(os.path.join(folder, "Skeleton enemy.png")).convert("RGBA")
    rows = [("attack", 13), ("death", 13), ("walk", 12), ("idle", 4), ("hurt", 3)]
    out = {a: [im.crop((k * 64, r * 64, k * 64 + 64, r * 64 + 64)) for k in range(n)] for r, (a, n) in enumerate(rows)}
    out = {a: out[a] for a in ("idle", "walk", "attack", "hurt", "death")}
    box = box_of([f for fs in out.values() for f in fs])
    out = {a: [f.crop(box) for f in fs] for a, fs in out.items()}
    rest = box_of(out["idle"])
    return out, (feet_x(out["idle"], rest[3]), rest[3])


def effect(pack, src):
    if isinstance(src, list):
        frames = [Image.open(os.path.join(pack, f)).convert("RGBA") for f in src]
    else:
        frames = cut(os.path.join(pack, src))
    box = box_of(frames)
    frames = [f.crop(box) for f in frames]
    return frames, (frames[0].width // 2, frames[0].height // 2)


def drawing(name, frames, foot, rest=None):
    """Un dessin recadré sur ce qu'il montre (moins de mémoire en jeu), ancré au même pied ; [rest] : la taille du
    personnage au repos, qui le place face aux héros (sans elle, toute la case : il se tenait trop loin)."""
    if rest is None:
        return pxpack.encode(name, frames, foot[0], foot[1])
    b = box_of(frames)
    b = (b[0], b[1], b[2], max(b[3], foot[1]))
    return pxpack.encode(name, [f.crop(b) for f in frames], foot[0] - b[0], foot[1] - b[1], rest)


def rest_of(anims, foot):
    """La taille du personnage au repos, qui le place face aux héros : la hauteur de son repos, et une largeur
    centrée sur ses pieds, deux fois la distance des pieds à son dos (une arme tendue devant ne l'éloigne pas)."""
    b = box_of(anims["idle"])
    return max(2 * (foot[0] - b[0]), 16), b[3] - b[1]


def reach_frame(frames):
    """L'image où le coup porte : celle où le dessin va le plus loin devant lui (ils regardent à droite)."""
    best, at = -1, 0
    for i, f in enumerate(frames):
        b = mask(f).getbbox()
        if b and b[2] > best:
            best, at = b[2], i
    return at


def kotlin_table(rows):
    """RpgCritterTables.kt : pour chaque coup de chaque critter, l'image où il porte."""
    body = ", ".join('"%s" to %d' % (k, v) for k, v in rows)
    return ("package com.Atom2Universe.app.crypto.rpg.ui\n\n"
            "// Écrit par tools/pixel/convertir_foozle.py --ecrire : ne pas retoucher à la main.\n\n"
            "/** L'image où porte chaque coup des critters (`fz_<perso>_<coup>`) : celle où le dessin va le plus loin devant lui. */\n"
            "internal object RpgCritterTables {\n    val HITS = mapOf(%s)\n}\n" % body)


def main():
    pack, skel, out = sys.argv[1], sys.argv[2], sys.argv[3]
    os.makedirs(out, exist_ok=True)
    write = "--ecrire" in sys.argv
    liste = ["Personnages Foozle (CC0) et squelette (CC0) : un GIF par personnage, notre héros à gauche pour la taille.",
             "Fait par tools/pixel/convertir_foozle.py. Dans le jeu (rien de branché) : personnages/foozle.txt, personnages/squelette.txt.", ""]
    parts, hits = [], []
    for n, (key, name, anims) in enumerate(PERSOS, 1):
        a, foot = load(pack, anims)
        gif(name, a, foot, os.path.join(out, "%02d %s.gif" % (n, key)))
        size = next(iter(a.values()))[0].size
        liste.append("%02d %-12s %-34s cadre %d x %d   %s" % (n, key, name, size[0], size[1],
                                                           ", ".join("%s (%d)" % (k, len(v)) for k, v in a.items())))
        parts += [drawing("fz_%s_%s" % (key, k), v, foot, rest_of(a, foot)) for k, v in a.items()]
        hits += [("%s_%s" % (key, k), reach_frame(v)) for k, v in a.items() if k.startswith("attack") or k == "heavy"]
        print(key, size, len(a))
    a, foot = skeleton(skel)
    gif("Squelette", a, foot, os.path.join(out, "%02d squelette.gif" % (len(PERSOS) + 1)))
    liste.append("%02d %-12s %-34s cadre %d x %d   %s" % (len(PERSOS) + 1, "squelette", "Squelette (Skeleton enemy)",
                                                       a["idle"][0].width, a["idle"][0].height,
                                                       ", ".join("%s (%d)" % (k, len(v)) for k, v in a.items())))
    skel_parts = [drawing("sq_%s" % k, v, foot, rest_of(a, foot)) for k, v in a.items()]
    fx = [(name, *effect(pack, src)) for name, src in EFFETS]
    pxpack.sheet("Effets Foozle", [(n, f) for n, f, _ in fx], os.path.join(out, "effets"))
    liste += ["", "Effets : " + ", ".join("%s (%d)" % (n, len(f)) for n, f, _ in fx)]
    with open(os.path.join(out, "LISTE.txt"), "w", encoding="utf-8", newline="\r\n") as f:
        f.write("\n".join(liste) + "\n")
    if write:
        k1 = pxpack.write("personnages/foozle", [
            "Les personnages des packs Foozle (CC0, foozle.io) : souris et les ennemis « Critters » 1 à 3.",
            "Fait par tools/pixel/convertir_foozle.py --ecrire : ne pas modifier à la main.",
            "fz_<perso>_<animation>, cadre commun par perso, ancrés aux pieds, regardent à droite."], parts)
        k2 = pxpack.write("personnages/squelette", [
            "Le squelette du pack « Skeleton enemy » (CC0).",
            "Fait par tools/pixel/convertir_foozle.py --ecrire : ne pas modifier à la main.",
            "sq_<idle|attack|hurt|walk|death>, regarde à droite."], skel_parts)
        k3 = pxpack.write("effets/foozle_effets", [
            "Effets et projectiles des packs Foozle (CC0).",
            "Fait par tools/pixel/convertir_foozle.py --ecrire : ne pas modifier à la main."],
            [drawing(n, f, c) for n, f, c in fx])
        print("écrit : foozle %d Ko, squelette %d Ko, effets %d Ko" % (k1, k2, k3))
        ui = os.path.join(REPO, "app", "src", "main", "java", "com", "Atom2Universe", "app", "crypto", "rpg", "ui", "RpgCritterTables.kt")
        with open(ui, "w", encoding="utf-8", newline="\n") as f:
            f.write(kotlin_table(hits))


if __name__ == "__main__":
    main()
