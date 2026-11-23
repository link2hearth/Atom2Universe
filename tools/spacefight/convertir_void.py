"""Les vaisseaux des packs « Void » de Foozle (CC0) pour Space Fight, en version à part : ils ne remplacent ni ne
rejoignent les vaisseaux du pack dylestorm (vaisseaux.txt). Rien n'est branché dans le jeu.

    python -I tools/spacefight/convertir_void.py "<dossier Foozle CC0>" "<dossier des planches>" [--zones] [--ecrire]

Ce qu'il y a dans les packs :
    trois peuples (Kla'ed rouge, Nairan vert, Nautolan brun), chacun 6 petits vaisseaux (bombardier, chasseur,
    frégate, éclaireur, soutien, torpilleur) et 2 grands (croiseur, cuirassé) ; pour chacun : le dessin de base, ses
    réacteurs animés, ses armes qui tirent, son bouclier, sa destruction ; et les tirs du peuple ;
    le vaisseau du joueur : 4 états d'usure, 4 moteurs (et leurs flammes au repos / à fond), 4 armes, 4 boucliers,
    les tirs de ses armes ; un astéroïde (et son explosion, sa traînée de feu), une planète qui tourne, 12 bonus.

Comme pour convertir_shmup.py, chaque dessin de base a une carte de zones (même format, mêmes lettres) :
    a coque (la couleur du peuple : on la teint), b verrière et feux bleus, c feux orange, d structure, e liseré.
Les calques d'un même vaisseau (base, réacteurs, armes, bouclier, destruction) sont découpés dans le même cadre :
posés au même point, ils se superposent.

Avec --ecrire : app/src/main/assets/pixel/vaisseaux/void.txt (dessins) et void_zones.txt (zones), au format de PxPack.kt.
Noms : void_<peuple>_<vaisseau>[_engine|_weapons|_shield|_death], void_<peuple>_tir_<nom>, void_joueur_*,
void_asteroide*, void_planete, void_bonus_*.
"""
import colorsys
import glob
import os
import sys

from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import convertir_shmup as shmup  # noqa: E402  (tint, encode, SKINS, ZONE_COLORS)

RACINE = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(RACINE, "app", "src", "main", "assets", "pixel")
try:
    FONT = ImageFont.truetype("arial.ttf", 13)
except OSError:
    FONT = ImageFont.load_default()

PEUPLES = [
    ("klaed", "Foozle_2DS0012_Void_EnemyFleet_1/Kla'ed", {"base": "Base", "engine": "Engine", "weapons": "Weapons",
                                                           "shield": "Shield", "death": "Destruction", "tirs": "Projectiles"}),
    ("nairan", "Foozle_2DS0013_Void_EnemyFleet_2/Nairan", {"base": "Designs - Base", "engine": "Engine Effects", "weapons": "Weapons",
                                                           "shield": "Shields", "death": "Destruction", "tirs": "Weapon Effects - Projectiles"}),
    ("nautolan", "Foozle_2DS0014_Void_EnemyFleet_3/Nautolan", {"base": "Designs - Base", "engine": "Engine Effects", "weapons": "Weapons",
                                                               "shield": "Shields", "death": "Destruction", "tirs": "Weapon Effects - Projectiles"}),
]
VAISSEAUX = [("bombardier", "Bomber"), ("chasseur", "Fighter"), ("fregate", "Frigate"), ("eclaireur", "Scout"),
             ("soutien", "Support"), ("torpilleur", "Torpedo"), ("croiseur", "Battlecruiser"), ("cuirasse", "Dreadnought")]

# Corrections de zones à la main, comme dans convertir_shmup.py : {"void_klaed_fregate": {"20c6f6": "b", (x0, y0, x1, y1): "d"}}.
CORRECTIONS = {}

# Le métal mauve-gris commun aux trois peuples : toujours la structure, même quand il paraît un peu coloré.
METAL = {"000000", "3e3546", "625565", "2e222f", "514554", "524654", "7f708a", "694f62", "8d7a91", "313638", "9babb2"}


def strip(path):
    """Les images d'une bande de cases carrées (hauteur = côté)."""
    im = Image.open(path).convert("RGBA")
    n = max(1, im.width // im.height)
    return [im.crop((k * im.height, 0, (k + 1) * im.height, im.height)) for k in range(n)]


def find(folder, word):
    """Le PNG du dossier dont le nom contient [word] (« Support » trouve « Support ship » et « Support Ship »)."""
    for f in sorted(glob.glob(os.path.join(folder, "PNGs", "*.png"))):
        if word.lower() in os.path.basename(f).lower():
            return f
    return None


def union(frames):
    b = None
    for f in frames:
        s = f.getbbox()
        if s:
            b = s if b is None else (min(b[0], s[0]), min(b[1], s[1]), max(b[2], s[2]), max(b[3], s[3]))
    return b


def hsv(rgb):
    h, s, v = colorsys.rgb_to_hsv(*(c / 255 for c in rgb))
    return h * 360, s, v


def zones(name, im):
    """La carte des zones : les gris et les sombres sont la structure ; parmi les couleurs vives, le groupe de teinte
    le plus étendu est la coque, les bleus et cyans la verrière, les oranges et jaunes les feux, le reste le liseré."""
    px = im.load()
    w, h = im.size
    counts = {}
    for y in range(h):
        for x in range(w):
            p = px[x, y]
            if p[3] > 0:
                counts[p[:3]] = counts.get(p[:3], 0) + 1
    zone = {}
    vivid = []
    for c in counts:
        hh, s, v = hsv(c)
        if name.startswith("void_joueur") and "moteur" not in name and s < .15 and v > .6:
            zone[c] = "a"  # le vaisseau du joueur est blanc : sa coque est le blanc
        elif "%02x%02x%02x" % c in METAL or v < .12 or s < .10:
            zone[c] = "d"
        else:
            vivid.append(c)
    groups = []
    for c in sorted(vivid, key=lambda c: -counts[c]):
        hc = hsv(c)[0]
        for g in groups:
            if shmup.hue_gap(hc, g["h"]) < 30:
                g["cols"].append(c); g["n"] += counts[c]
                break
        else:
            groups.append({"h": hc, "cols": [c], "n": counts[c]})
    groups.sort(key=lambda g: -g["n"])
    for i, g in enumerate(groups):
        z = "a" if i == 0 else "b" if 165 <= g["h"] <= 245 else "c" if 15 <= g["h"] <= 65 else "e"
        for c in g["cols"]:
            zone[c] = z
    fix = CORRECTIONS.get(name, {})
    for key, z in fix.items():
        if isinstance(key, str):
            zone[tuple(int(key[i:i + 2], 16) for i in (0, 2, 4))] = z
    grid = [[zone[px[x, y][:3]] if px[x, y][3] > 0 else "." for x in range(w)] for y in range(h)]
    for key, z in fix.items():
        if isinstance(key, tuple):
            x0, y0, x1, y1 = key
            for y in range(y0, y1 + 1):
                for x in range(x0, x1 + 1):
                    if grid[y][x] != ".":
                        grid[y][x] = z
    return grid


def load(pack):
    """Tous les dessins : [(nom, images, avec zones ?)], les calques d'un vaisseau dans le même cadre."""
    out = []
    for key, rel, dirs in PEUPLES:
        root = os.path.join(pack, rel)
        for vk, word in VAISSEAUX:
            layers = {"": [Image.open(find(os.path.join(root, dirs["base"]), word)).convert("RGBA")]}
            for lk in ("engine", "weapons", "shield", "death"):
                f = find(os.path.join(root, dirs[lk]), word)
                if f:
                    layers["_" + lk] = strip(f)
            box = union([f for fs in layers.values() for f in fs])
            for lk, fs in layers.items():
                out.append(("void_%s_%s%s" % (key, vk, lk), [f.crop(box) for f in fs], lk == ""))
        for f in sorted(glob.glob(os.path.join(root, dirs["tirs"], "PNGs", "*.png"))):
            name = os.path.basename(f)[:-4].split(" - ")[-1].strip().lower().replace(" ", "_")
            im = Image.open(f).convert("RGBA")
            fs = strip(f) if im.width >= 2 * im.height and im.height >= 16 else [im]
            out.append(("void_%s_tir_%s" % (key, name), crop_all(fs), False))
    # Le vaisseau du joueur : usure, moteurs et leurs flammes, armes, boucliers, dans le cadre de 48 (64 pour les boucliers).
    ms = os.path.join(pack, "Foozle_2DS0011_Void_MainShip/Main Ship")
    usure = [("", "Full health"), ("_abime", "Slight damage"), ("_endommage", "Damaged"), ("_epave", "Very damaged")]
    moteurs = [("base", "Base Engine"), ("pulse", "Big Pulse Engine"), ("rafale", "Burst Engine"), ("turbo", "Supercharged Engine")]
    armes = [("canon", "Auto Cannon"), ("gros", "Big Space Gun"), ("roquettes", "Rockets"), ("zappeur", "Zapper")]
    boucliers = [("avant", "Front Shield"), ("avant_cotes", "Front and Side Shield"), ("invincible", "Invincibility Shield"), ("rond", "Round Shield")]
    for k, w in usure:
        out.append(("void_joueur" + k, [Image.open(find(os.path.join(ms, "Main Ship - Bases"), w)).convert("RGBA")], k == ""))
    for k, w in moteurs:
        out.append(("void_joueur_moteur_" + k, [Image.open(find(os.path.join(ms, "Main Ship - Engines"), w + ".")).convert("RGBA")], True))
        for mode, mw in (("repos", "Idle"), ("fond", "Powering")):
            out.append(("void_joueur_flamme_%s_%s" % (k, mode), strip(find(os.path.join(ms, "Main Ship - Engine Effects"), "%s - %s" % (w, mw))), False))
    for k, w in armes:
        out.append(("void_joueur_arme_" + k, strip(find(os.path.join(ms, "Main Ship - Weapons"), w)), False))
    for k, w in boucliers:
        fs = strip(find(os.path.join(ms, "Main Ship - Shields"), w))
        out.append(("void_joueur_bouclier_" + k, [f.crop((8, 8, 56, 56)) for f in fs] if False else fs, False))
    for k, w in [("canon", "Auto cannon"), ("gros", "Big Space Gun"), ("roquette", "Rocket"), ("zappeur", "Zapper")]:
        f = find(os.path.join(pack, "Foozle_2DS0011_Void_MainShip/Main ship weapons"), w)
        out.append(("void_joueur_tir_" + k, crop_all(strip(f)), False))
    env = os.path.join(pack, "Foozle_2DS0015_Void_EnvironmentPack")
    out.append(("void_asteroide", crop_all(strip(os.path.join(env, "Asteroids/PNGs/Asteroid 01 - Base.png"))), True))
    out.append(("void_asteroide_explose", crop_all(strip(os.path.join(env, "Asteroids/PNGs/Asteroid 01 - Explode.png"))), False))
    out.append(("void_asteroide_feu", crop_all(strip(os.path.join(env, "Effects/PNGs/Asteroid - Flame.png"))), False))
    out.append(("void_planete", crop_all(strip(os.path.join(env, "Planets/PNGs/Earth-Like planet.png"))), False))
    pk = os.path.join(pack, "Foozle_2DS0016_Void_PickupsPack")
    for f in sorted(glob.glob(os.path.join(pk, "*", "PNGs", "*.png"))):
        name = os.path.basename(f)[:-4].split(" - ")[-1].strip().lower().replace(" ", "_")
        kind = {"Engines": "moteur", "Shield Generators": "bouclier", "Weapons": "arme"}[os.path.basename(os.path.dirname(os.path.dirname(f)))]
        out.append(("void_bonus_%s_%s" % (kind, name), crop_all(strip(f)), False))
    return out


def crop_all(fs):
    b = union(fs)
    return [f.crop(b) for f in fs]


def planche(items, path, scale=2, with_zones=False):
    """Pour chaque vaisseau : son dessin, (sa carte de zones), puis les exemples de skins de convertir_shmup.SKINS."""
    pad = 8
    cells = []
    for name, im in items:
        grid = zones(name, im)
        imgs = [im] + ([shmup.zone_map(im, grid)] if with_zones else []) + [shmup.tint(im, grid, k) for k in shmup.SKINS]
        cells.append((name, imgs))
    cw = max(sum(i.width for i in imgs) * scale + pad * (len(imgs) + 1) for _, imgs in cells)
    ch = max(max(i.height for i in imgs) * scale for _, imgs in cells) + 26
    cols = max(1, 2600 // cw)
    sheet = Image.new("RGBA", (cols * cw, ((len(cells) + cols - 1) // cols) * ch), (22, 22, 34, 255))
    d = ImageDraw.Draw(sheet)
    for k, (name, imgs) in enumerate(cells):
        x = (k % cols) * cw + pad; y = (k // cols) * ch
        d.text((x, y + 4), name, font=FONT, fill=(235, 235, 235, 255))
        for im in imgs:
            big = im.resize((im.width * scale, im.height * scale), Image.NEAREST)
            sheet.alpha_composite(big, (x, y + 20 + (ch - 22 - big.height) // 2))
            x += big.width + pad
    sheet.save(path)
    print("%s : %d dessins" % (os.path.basename(path), len(cells)))


def gif(drawings, path, scale=2):
    """Les vaisseaux d'un peuple qui volent (réacteurs), tirent (armes), se protègent (bouclier) puis explosent."""
    by = dict((n, f) for n, f, _ in drawings)
    ships = [n for n, _, z in drawings if z]
    cw = max(by[n][0].width for n in ships) * scale + 16
    chh = max(by[n][0].height for n in ships) * scale + 30
    cols = min(len(ships), 8)
    W, H = cols * cw, ((len(ships) + cols - 1) // cols) * chh + 24
    steps = [("vol", 20), ("tir", 30), ("bouclier", 20), ("destruction", 24)]
    pages = []
    for phase, n in steps:
        for t in range(n):
            p = Image.new("RGBA", (W, H), (14, 14, 26, 255))
            d = ImageDraw.Draw(p)
            d.text((6, 4), phase, font=FONT, fill=(255, 230, 160))
            for k, s in enumerate(ships):
                f = Image.new("RGBA", by[s][0].size)
                if phase == "destruction" and s + "_death" in by:
                    fs = by[s + "_death"]
                    f.alpha_composite(fs[min(t, len(fs) - 1)])
                else:
                    if s + "_engine" in by:
                        fs = by[s + "_engine"]; f.alpha_composite(fs[t % len(fs)])
                    if phase == "tir" and s + "_weapons" in by:
                        fs = by[s + "_weapons"]; f.alpha_composite(fs[t % len(fs)])
                    f.alpha_composite(by[s][0])
                    if phase == "bouclier" and s + "_shield" in by:
                        fs = by[s + "_shield"]; f.alpha_composite(fs[t % len(fs)])
                x, y = (k % cols) * cw + 8, (k // cols) * chh + 24
                d.text((x, y), s.split("_", 2)[2], font=FONT, fill=(200, 200, 210))
                p.alpha_composite(f.resize((f.width * scale, f.height * scale), Image.NEAREST), (x, y + 16))
            pages.append(p.convert("RGB").quantize(colors=255, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE))
    pages[0].save(path, save_all=True, append_images=pages[1:], duration=100, loop=0, disposal=1)


def main():
    pack, out = sys.argv[1], sys.argv[2]
    os.makedirs(out, exist_ok=True)
    z = "--zones" in sys.argv
    items = load(pack)
    small = [(n, f[0]) for n, f, zz in items if zz and f[0].height <= 64 and n.startswith("void_") and "_joueur" not in n and "asteroide" not in n]
    big = [(n, f[0]) for n, f, zz in items if zz and f[0].height > 64]
    player = [(n, f[0]) for n, f, zz in items if zz and ("_joueur" in n or "asteroide" in n)]
    suffix = "zones" if z else "skins"
    planche(small, os.path.join(out, "%s_petits.png" % suffix), 2, z)
    planche(big, os.path.join(out, "%s_grands.png" % suffix), 2, z)
    planche(player, os.path.join(out, "%s_joueur.png" % suffix), 3, z)
    for key, _, _ in PEUPLES:
        gif([t for t in items if t[0].startswith("void_%s_" % key) and "_tir_" not in t[0]], os.path.join(out, "peuple_%s.gif" % key))
    others = [(n, f) for n, f, zz in items if not zz and not any(n.startswith("void_%s_" % k) and "_tir_" not in n for k, _, _ in PEUPLES)]
    sys.path.insert(0, os.path.join(RACINE, "tools", "pixel"))
    import pxpack
    pxpack.sheet("Void : tirs, joueur, décor, bonus", others, os.path.join(out, "tirs_joueur_decor_bonus"))
    if "--ecrire" in sys.argv:
        head = ["; Vaisseaux des packs « Void » de Foozle (CC0, foozle.io), version à part de Space Fight (rien de branché).",
                "; Fait par tools/spacefight/convertir_void.py --ecrire : ne pas modifier à la main.", ""]
        zhead = ["; Zones des vaisseaux Void : a coque, b verrière et feux bleus, c feux orange, d structure, e liseré.",
                 "; Fait par tools/spacefight/convertir_void.py --ecrire : corriger CORRECTIONS et relancer.", ""]
        body, zbody = [], []
        sys.path.insert(0, os.path.join(RACINE, "tools", "pixel"))
        for name, frames, zz in items:
            w, h = frames[0].size
            body.append(pxpack.encode(name, frames, w // 2, h // 2))
            if zz:
                zbody += shmup.encode(name + "_zones", frames[0], zones(name, frames[0])) + [""]
        open(os.path.join(ASSETS, "vaisseaux/void.txt"), "w", encoding="utf-8", newline="\n").write("\n".join(head) + "\n".join(body))
        open(os.path.join(ASSETS, "vaisseaux/void_zones.txt"), "w", encoding="utf-8", newline="\n").write("\n".join(zhead + zbody))
        print("vaisseaux/void.txt (%d Ko) et void_zones.txt écrits : %d dessins" % (
            os.path.getsize(os.path.join(ASSETS, "vaisseaux/void.txt")) // 1024, len(items)))


if __name__ == "__main__":
    main()
