"""Convertit les images du pack « Legacy Collection » (ansimuz, CC0) en planches texte pour l'Aventure.

    python -I tools/rpg/convertir_pack.py "<dossier Assets du pack>"

Écrit app/src/main/assets/pixel/personnages/aventure_heros_et_monstres.txt (personnages, monstres, effets) et decors/aventure_mondes.txt (décors des
six mondes, en bandes à répéter). Le format est lu par games/pixel/PxPack.kt :

    @nom images largeur hauteur piedX piedY largeurRepos hauteurRepos base
    ~rrggbb rrggbb …        la palette de ce dessin, une couleur par lettre de ALPHABET
    lignes                  « hauteur » lignes par image ; 12a = douze pixels « a » ; le point est le vide

Les images d'une animation sont rognées sur la même boîte ; (piedX, piedY) est le milieu bas de la première.
Rien n'est retourné ni repeint ici (sauf les décors) : le sens et les couleurs de chaque rôle se règlent dans
RpgArt.kt. Pour un décor, « base » est le nombre de lignes entre le bas de la bande et le bas de l'image.
"""
import colorsys
import os
import re
import sys
from PIL import Image

ROOT = sys.argv[1]
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "app", "src", "main", "assets", "pixel")
ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&()*+,-/:<=>?[]^_{|}"
H, GROUND, EXTRA = 76, 64, 76  # la bande de la maquette ; EXTRA lignes de plus vers le haut pour une bande plus haute

GC = "Gothicvania/Characters/"
GE = "Gothicvania/Environments/"
TK = GC + "Terrible Knight/Sprites/"
HB = GC + "Bridge Heroine/Heroine base/Sprites/"
T = "TinyRPG/Characters/Battle Sprites/"
M = "Misc/Characters/"
WP = "Warped/Characters/"
FX = "Explosions and Magic/"
G2 = FX + "Grotto-escape-2-FX/sprites/"

# nom -> dossier d'images [, nom de l'animation dont on reprend le point des pieds (même toile)]
SPRITES = [
    # Le héros.
    ("knight_idle", TK + "Idle"), ("knight_run", TK + "Run", "knight_idle"), ("knight_slash", TK + "SwordSlash", "knight_idle"),
    ("knight_hurt", TK + "Hurt", "knight_idle"),
    # Les compagnons.
    ("sword_idle", HB + "idle"), ("sword_run", HB + "run", "sword_idle"), ("sword_act", HB + "player-attack", "sword_idle"),
    ("bunny_idle", M + "sunny-bunny/Sprites/idle"), ("bunny_run", M + "sunny-bunny/Sprites/run"), ("bunny_act", M + "sunny-bunny/Sprites/jump"),
    ("lancer", T + "Living Pack 1/Frog/Sprites"),
    ("gunner_idle", WP + "space-marine-lite/Sprites/Idle Gun/sprites"), ("gunner_run", WP + "space-marine-lite/Sprites/Run with Gun/sprites"),
    ("gunner_act", WP + "space-marine-lite/Sprites/Shoot/sprites"),
    ("lantern", GC + "death/Sprites/walk"),
    ("dancer_idle", GC + "Dancing Girl Files/sprites/hips"), ("dancer_run", GC + "Dancing Girl Files/sprites/Skip"),
    ("dancer_act", GC + "Dancing Girl Files/sprites/snap"),
    # Familiers et monstres (plusieurs servent aux deux).
    ("shroom", M + "sunny-mushroom/sprites/walking"), ("wolf", GC + "wolf-runing-cycle/Sprites"), ("crow", GC + "crow/Sprites/fly"),
    ("lizard", WP + "Grotto-escape-2-lizzard/sprites/walk"), ("bird_white", GC + "flying-bird/Sprites/white"),
    ("bird", GC + "flying-bird/Sprites/Colored"), ("imp", GC + "flying-eye-demon/Sprites"),
    ("snake", WP + "Grotto-escape-2-snake/sprites/walk"), ("froggy", M + "sunny-froggy/Sprites/walking"),
    ("toad", GC + "mutant-toad/Sprites/idle"), ("merman", GC + "meerman/Sprites"), ("reaper", GC + "death/Sprites/No-lamp-walk"),
    ("wisp", GC + "enemy-ghost/Sprites/no-particles"), ("skull", GC + "Fire-Skull-Files/Sprites/NoFire"),
    ("ghost", GC + "Ghost-Files/Sprites/Idle"), ("hound", GC + "Hell-Hound-Files/Sprites/Walk"),
    ("jumper", T + "Monster Pack Files/Sprites/Jumping-Demon"), ("treant", T + "Monster Pack Files/Sprites/Treant"),
    ("beast", GC + "Hell-Beast-Files/Idle/Sprites"),
    ("bug", WP + "alien-walking-enemy/Sprites/walk"), ("werewolf", GC + "WereWolf/Sprites/Idle"), ("werewolf_run", GC + "WereWolf/Sprites/run"),
    ("ogre", GC + "Ogre/Sprites/Idle"),
    ("ogre_bare", GC + "Ogre/Sprites/idle-unarmed"), ("mummy", T + "Living Pack 1/Mummy/Sprites"),
    ("nightmare", GC + "Nightmare-Files/Sprites/Idle"), ("dragon", GC + "Grotto-escape-2-boss-dragon/sprites/idle"),
    # Effets.
    ("fx_slash", G2 + "slash-horizontal"), ("fx_slash_up", G2 + "slash-upward"), ("fx_hit", FX + "Hit/Sprites"),
    ("fx_death", FX + "EnemyDeath/Sprites"), ("fx_boom", FX + "Explosions pack/explosion-1-b/Sprites"),
    ("fx_fireball", G2 + "fire-ball"), ("fx_shock", G2 + "electro-shock"), ("fx_orb", "Gothicvania/Misc/EnemyProjectile/Sprites"),
]


def nat(s):
    return [int(t) if t.isdigit() else t.lower() for t in re.split(r"(\d+)", s)]


def img(rel):
    return Image.open(os.path.join(ROOT, rel)).convert("RGBA")


def recolor(im, fn):
    """Applique fn(h, s, v) -> (h, s, v) à chaque couleur de l'image."""
    im = im.copy()
    px = im.load()
    cache = {}
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            if (r, g, b) not in cache:
                h, s, v = fn(*colorsys.rgb_to_hsv(r / 255, g / 255, b / 255))
                rr, gg, bb = colorsys.hsv_to_rgb(h % 1.0, min(1, max(0, s)), min(1, max(0, v)))
                cache[(r, g, b)] = (int(rr * 255), int(gg * 255), int(bb * 255))
            px[x, y] = cache[(r, g, b)] + (a,)
    return im


def vivid(im):
    """Plus gai : les sombres remontent, les couleurs sont plus franches ; les traits presque noirs restent."""
    return recolor(im, lambda h, s, v: (h, s, v) if v < .13 else (h, min(1.0, s * 1.25 + .04), min(1.0, v ** .72)))


def frames_of(rel):
    d = os.path.join(ROOT, rel)
    names = sorted((f for f in os.listdir(d) if f.lower().endswith(".png") and not f.startswith(".")), key=nat)
    frames = [Image.open(os.path.join(d, f)).convert("RGBA") for f in names]
    cw, ch = max(f.width for f in frames), max(f.height for f in frames)
    full = []
    for f in frames:
        c = Image.new("RGBA", (cw, ch))
        c.alpha_composite(f, (0, ch - f.height))
        full.append(c)
    return full


def reduce_colors(frames, name):
    """Pas plus de couleurs que de lettres : les plus rares rejoignent leur voisine la plus proche."""
    count = {}
    for f in frames:
        for c, n in ((p[:3], k) for k, p in (f.getcolors(f.width * f.height) or []) if p[3] >= 128):
            count[c] = count.get(c, 0) + n
    if len(count) <= len(ALPHABET):
        return frames, list(count)
    keep = sorted(count, key=lambda c: -count[c])[:len(ALPHABET)]
    print("   %s : %d couleurs ramenées à %d" % (name, len(count), len(keep)))
    near = {c: min(keep, key=lambda q: 2 * (q[0] - c[0]) ** 2 + 4 * (q[1] - c[1]) ** 2 + 3 * (q[2] - c[2]) ** 2) for c in count}
    out = []
    for f in frames:
        f = f.copy()
        px = f.load()
        for y in range(f.height):
            for x in range(f.width):
                p = px[x, y]
                if p[3] >= 128:
                    px[x, y] = near[p[:3]] + (255,)
        out.append(f)
    return out, keep


def encode(name, frames, ax, ay, rw, rh, base=0):
    """Le texte d'un dessin : en-tête, palette, lignes."""
    frames, colors = reduce_colors(frames, name)
    letter = {c: ALPHABET[i] for i, c in enumerate(colors)}
    w, h = frames[0].size
    lines = ["@%s %d %d %d %d %d %d %d %d" % (name, len(frames), w, h, ax, ay, rw, rh, base),
             "~" + " ".join("%02x%02x%02x" % c for c in colors)]
    for f in frames:
        px = f.load()
        for y in range(h):
            row = []
            run, last = 0, None
            for x in range(w):
                p = px[x, y]
                ch = letter[p[:3]] if p[3] >= 128 else "."
                if ch == last:
                    run += 1
                else:
                    if last is not None:
                        row.append((str(run) if run > 1 else "") + last)
                    run, last = 1, ch
            row.append((str(run) if run > 1 else "") + last)
            lines.append("".join(row))
    return "\n".join(lines) + "\n"


def sprite(name, rel, anchor=None, boxes={}):
    full = frames_of(rel)
    bb = [f.getbbox() for f in full if f.getbbox()]
    box = (min(b[0] for b in bb), min(b[1] for b in bb), max(b[2] for b in bb), max(b[3] for b in bb))
    rest = boxes[anchor] if anchor else (full[0].getbbox() or box)
    boxes[name] = full[0].getbbox() or box
    frames = [f.crop(box) for f in full]
    if name.startswith("sword_"):
        # L'œil de la bretteuse, rouge comme sa tunique dans le pack, passe en bleu nuit (oeil_bretteuse.py).
        import oeil_bretteuse
        oeil_bretteuse.fix(frames, name)
    ax = (rest[0] + rest[2]) // 2 - box[0]
    ay = rest[3] - box[1]
    return encode(name, frames, ax, ay, rest[2] - rest[0], rest[3] - rest[1])


def strip(name, im, src_y, dest_y=0, rows=None):
    """Une bande de décor : la ligne src_y de l'image tombe en dest_y dans la bande de 76 ; on garde EXTRA lignes au-dessus."""
    r0 = max(0, src_y - EXTRA) if dest_y == 0 else src_y
    r1 = min(im.height, src_y + (rows if rows is not None else H - dest_y))
    base = H - (dest_y + (r1 - src_y))
    part = im.crop((0, r0, im.width, r1))
    return encode(name, [part], 0, 0, part.width, part.height, max(0, base))


def decor():
    out = []
    # Monde 1, Prairie : country-platform.
    c = GE + "country-platform-files/layers/"
    out.append(strip("w0_back", vivid(img(c + "country-platform-back.png")), 34))
    out.append(strip("w0_forest", vivid(img(c + "country-platform-forest.png")), 74))
    grass = vivid(img(c + "country-platform-tiles-example.png").crop((0, 0, 176, 224)))
    # Le bord droit de la découpe attrape une touffe d'une plateforme voisine : elle flottait au-dessus du chemin, au raccord.
    grass.paste((0, 0, 0, 0), (168, 140, 176, 156))
    out.append(strip("w0_grass", grass, 128))
    tree = img(c + "country-platform-tileset.png").crop((36, 0, 176, 104))
    tree = vivid(tree.crop(tree.getbbox()))
    out.append(encode("w0_tree", [tree], 0, 0, tree.width, tree.height, 22))
    # Monde 2, Forêt : forest-road.
    c = GE + "forest-road-background/PNG/"
    out.append(strip("w1_back", vivid(img(c + "back.png")), 110))
    out.append(strip("w1_middle", vivid(img(c + "middle.png")), 124))
    out.append(strip("w1_front", vivid(img(c + "front.png")), 148))
    # Monde 3, Grotte : caverns, une arche de rocky-pass assombrie, des cristaux.
    c = GE + "caverns-files-web/layers/"
    out.append(strip("w2_back", vivid(recolor(img(c + "background.png"), lambda h, s, v: (h, s, v * 1.9 + .04))), 60))
    arch = recolor(img(GE + "Rocky Pass Files/PNG/near.png"), lambda h, s, v: (.72, s * .5, v * .42))
    out.append(strip("w2_arch", vivid(arch), 150))
    out.append(strip("w2_walls", vivid(img(c + "back-walls.png")), 44))
    out.append(strip("w2_floor", vivid(img(c + "tiles.png").crop((16, 0, 112, 288))), 246, GROUND - 6))
    for k in (1, 2):
        cr = vivid(img(GE + "Rocky Pass Files/PNG/Props/crystal-%d.png" % k))
        out.append(encode("w2_crystal%d" % k, [cr], 0, 0, cr.width, cr.height, 10))
    # Monde 4, Désert : Mountain Dusk, version C (canyon).
    c = GE + "Mountain Dusk/Version C/layers/"
    out.append(strip("w3_back", vivid(img(c + "sky.png")), 44))
    out.append(strip("w3_clouds", vivid(img(c + "clouds.png")), 14))
    out.append(strip("w3_far", vivid(img(c + "far-mountains.png")), 62))
    out.append(strip("w3_canyon", vivid(img(c + "canyon.png")), 82))
    out.append(strip("w3_front", vivid(img(c + "front.png")), 96, 0, GROUND))
    # Monde 5, Glace : Mountain Dusk, version B, repeinte en bleu.
    c = GE + "Mountain Dusk/version B/Layers/"

    def ice(rel, sat, val, add):
        return vivid(recolor(img(c + rel), lambda h, s, v: (.58, s * sat, min(1, v * val + add))))
    out.append(strip("w4_back", ice("sky.png", .5, 1.0, .05), 150))
    out.append(strip("w4_far", ice("far-mountains.png", .35, 1.0, .12), 78))
    out.append(strip("w4_mid", ice("middle-mountains.png", .5, 1.05, .1), 52))
    out.append(strip("w4_firs", ice("far-trees.png", .5, 1.3, .1), 126))
    out.append(strip("w4_near", ice("near-trees.png", .6, 1.6, .12), 140))
    # Monde 6, Volcan : lava-background, couleurs du pack (les couleurs vives ne lui vont pas).
    c = GE + "lava-background/PNG/"
    out.append(strip("w5_back", img(c + "background.png"), 96))
    out.append(strip("w5_rocks", img(c + "middle-rocks.png"), 150))
    out.append(strip("w5_lava", img(c + "lava-tile.png"), 0, GROUND - 12, 14))
    return out


HEAD = "; Dessins tirés du pack « Legacy Collection » d'ansimuz (domaine public, CC0), convertis par tools/rpg/convertir_pack.py.\n" \
       "; Format : voir games/pixel/PxPack.kt. Ne pas retoucher à la main ce qui se refait par le script.\n\n"

if __name__ == "__main__":
    parts = []
    for entry in SPRITES:
        parts.append(sprite(*entry))
    text = HEAD + "\n".join(parts)
    with open(os.path.join(OUT, "personnages/aventure_heros_et_monstres.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print("personnages/aventure_heros_et_monstres.txt", len(SPRITES), "dessins,", len(text) // 1024, "Ko")
    parts = decor()
    text = HEAD + "\n".join(parts)
    with open(os.path.join(OUT, "decors/aventure_mondes.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print("decors/aventure_mondes.txt", len(parts), "bandes,", len(text) // 1024, "Ko")
