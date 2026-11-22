"""Fabrique les flammes et les effets des monstres à aura de l'Aventure, à partir de deux packs.

    python -I tools/rpg/convertir_aura.py "<dossier Assets du pack Legacy>" "<dossier du Gigapack>" [planche.png]

Écrit app/src/main/assets/pixel/effets/auras.txt, au même format que personnages/aventure_heros_et_monstres.txt (voir games/pixel/PxPack.kt) :

- aura_flame : la flamme du crâne de feu du pack « Legacy Collection » (ansimuz, CC0 ; Gothicvania, Fire-Skull, huit
  images). On n'en garde que la silhouette, crâne compris, repeinte en trois tons d'après la distance au bord.
- aura_fire_a, aura_fire_b : deux feux en boucle du « Super Pixel Effects Gigapack (Free Version) » de Will Tice /
  unTied Games (licence : utilisable dans un jeu, avec son nom dans les remerciements ; pas de redistribution du pack).
- aura_sparkle, aura_bolt : du même Gigapack, les étincelles et les arcs électriques qui passent devant le monstre.

Aucun dessin ne garde ses couleurs : chacun est ramené à trois couleurs repères (TONES : le sombre, le franc, le
clair) plus un blanc de cœur, que RpgArt remplace par les tons de chaque aura avant d'étirer l'effet à la taille du
monstre.
"""
import os
import re
import sys
from PIL import Image

ROOT = sys.argv[1]
GIGA = sys.argv[2]
SHEET = sys.argv[3] if len(sys.argv) > 3 else None
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
sys.argv = [sys.argv[0], ROOT]  # convertir_pack lit argv[1] au chargement
from convertir_pack import encode, OUT  # noqa: E402

FIRE = "Gothicvania/Characters/Fire-Skull-Files/Sprites/Fire"
# Le sombre, le franc, le clair : les mêmes repères que RpgArt.AURA_MARKS. Le blanc du cœur reste blanc.
TONES = [(128, 0, 0), (255, 0, 0), (255, 255, 0)]
CORE = (226, 241, 241)
# À combien de pixels du bord finit le premier ton de la silhouette, puis le deuxième.
RIM, MID = 3, 8

# Les effets du Gigapack : nom du dessin, dossier (sous PNG/), et le repère de chacune de ses couleurs.
RED, ORANGE, YELLOW, PALE, SKY, ICE = (252, 88, 66), (252, 176, 75), (252, 214, 75), (253, 234, 165), (121, 200, 250), (188, 227, 252)
GIGAPACK = [
    ("aura_fire_a", "Fire/fire_looping_003A/fire_looping_003A_small_orange", {RED: 0, ORANGE: 1, YELLOW: 2, PALE: 2}),
    ("aura_fire_b", "Fire/fire_looping_004A/fire_looping_004A_small_orange", {RED: 0, ORANGE: 1, YELLOW: 2, PALE: 2}),
    ("aura_sparkle", "Fantasy Spells/status_sparkling_001/status_sparkling_001_small_yellow", {ORANGE: 1, YELLOW: 2, PALE: 2}),
    ("aura_bolt", "Lightning/lightning_aura_002/lightning_aura_002_small_blue", {SKY: 1, ICE: 2}),
]


def nat(s):
    return [int(t) if t.isdigit() else t.lower() for t in re.split(r"(\d+)", s)]


def load(folder):
    names = sorted((f for f in os.listdir(folder) if f.lower().endswith(".png") and not f.startswith(".")), key=nat)
    return [Image.open(os.path.join(folder, f)).convert("RGBA") for f in names]


def depth(mask, w, h):
    """Pour chaque pixel plein, sa distance au vide (en pas de quatre voisins), par érosions successives."""
    d = [[0] * w for _ in range(h)]
    cur = [row[:] for row in mask]
    n = 0
    while any(any(r) for r in cur):
        n += 1
        nxt = [[False] * w for _ in range(h)]
        for y in range(h):
            for x in range(w):
                if not cur[y][x]:
                    continue
                d[y][x] = n
                nxt[y][x] = 0 < x < w - 1 and 0 < y < h - 1 and cur[y][x - 1] and cur[y][x + 1] and cur[y - 1][x] and cur[y + 1][x]
        cur = nxt
    return d


def silhouette(im):
    w, h = im.size
    px = im.load()
    d = depth([[px[x, y][3] >= 128 for x in range(w)] for y in range(h)], w, h)
    out = Image.new("RGBA", (w, h))
    o = out.load()
    for y in range(h):
        for x in range(w):
            if d[y][x]:
                o[x, y] = TONES[0 if d[y][x] <= RIM else 1 if d[y][x] <= MID else 2] + (255,)
    return out


def marked(im, table, name):
    """Chaque couleur du dessin remplacée par son repère ; le blanc du cœur reste."""
    out = im.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if a < 128:
                px[x, y] = (0, 0, 0, 0)
            elif (r, g, b) in table:
                px[x, y] = TONES[table[(r, g, b)]] + (255,)
            elif (r, g, b) != CORE:
                raise SystemExit("%s : couleur inattendue %s" % (name, (r, g, b)))
    return out


def cropped(frames):
    bb = [f.getbbox() for f in frames if f.getbbox()]
    box = (min(b[0] for b in bb), min(b[1] for b in bb), max(b[2] for b in bb), max(b[3] for b in bb))
    return [f.crop(box) for f in frames]


if __name__ == "__main__":
    drawings = [("aura_flame", cropped([silhouette(f) for f in load(os.path.join(ROOT, FIRE))]))]
    for name, rel, table in GIGAPACK:
        drawings.append((name, cropped([marked(f, table, name) for f in load(os.path.join(GIGA, "PNG", rel))])))
    parts = []
    for name, frames in drawings:
        w, h = frames[0].size
        # Le point des pieds : le milieu du bas. La taille au repos est celle de tout l'effet : c'est elle qu'on étire.
        parts.append(encode(name, frames, w // 2, h, w, h))
        print("  %s : %d images de %d x %d" % (name, len(frames), w, h))
    text = "; Les flammes et les effets des monstres à aura, fabriqués par tools/rpg/convertir_aura.py : la silhouette d'une flamme\n" \
           "; du pack « Legacy Collection » (ansimuz, CC0) et des effets du « Super Pixel Effects Gigapack » (Will Tice / unTied Games).\n" \
           "; Format : voir games/pixel/PxPack.kt. Ne pas retoucher à la main ce qui se refait par le script.\n\n" + "\n".join(parts)
    with open(os.path.join(OUT, "effets/auras.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print("effets/auras.txt : %d dessins, %d Ko" % (len(parts), len(text) // 1024))
    if SHEET:
        rows = [fr[:10] for _, fr in drawings]
        sheet = Image.new("RGBA", (max(sum(f.width + 2 for f in r) for r in rows), sum(r[0].height + 2 for r in rows)), (40, 60, 40, 255))
        y = 0
        for r in rows:
            x = 0
            for f in r:
                sheet.alpha_composite(f, (x, y))
                x += f.width + 2
            y += r[0].height + 2
        sheet.resize((sheet.width * 2, sheet.height * 2), Image.NEAREST).save(SHEET)
