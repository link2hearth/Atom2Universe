"""Tire du pack « Legacy Collection » (ansimuz, CC0) la flamme qui enveloppe les monstres à aura de l'Aventure.

    python -I tools/rpg/convertir_aura.py "<dossier Assets du pack>" [planche.png]

Écrit app/src/main/assets/rpg/pack_aura.txt, au même format que pack_sprites.txt (voir games/pixel/PxPack.kt).
La flamme est celle du crâne de feu (Gothicvania, Fire-Skull, huit images) : on n'en garde que la silhouette, crâne
compris, repeinte en trois tons d'après la distance au bord (le bord, le milieu, le cœur). Ces trois tons sont des
couleurs repères (TONES) : RpgArt les remplace par celles de chaque aura, et étire la flamme à la taille du monstre.
"""
import os
import re
import sys
from PIL import Image

ROOT = sys.argv[1]
SHEET = sys.argv[2] if len(sys.argv) > 2 else None
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from convertir_pack import encode, OUT  # noqa: E402

FIRE = "Gothicvania/Characters/Fire-Skull-Files/Sprites/Fire"
# Le bord, le milieu, le cœur : les mêmes repères que RpgArt.AURA_MARKS.
TONES = [(128, 0, 0), (255, 0, 0), (255, 255, 0)]
# À combien de pixels du bord finit le premier ton, puis le deuxième.
RIM, MID = 3, 8


def nat(s):
    return [int(t) if t.isdigit() else t.lower() for t in re.split(r"(\d+)", s)]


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
                inside = 0 < x < w - 1 and 0 < y < h - 1 and cur[y][x - 1] and cur[y][x + 1] and cur[y - 1][x] and cur[y + 1][x]
                nxt[y][x] = inside
        cur = nxt
    return d


def flame(im):
    w, h = im.size
    px = im.load()
    mask = [[px[x, y][3] >= 128 for x in range(w)] for y in range(h)]
    d = depth(mask, w, h)
    out = Image.new("RGBA", (w, h))
    o = out.load()
    for y in range(h):
        for x in range(w):
            if d[y][x]:
                o[x, y] = TONES[0 if d[y][x] <= RIM else 1 if d[y][x] <= MID else 2] + (255,)
    return out


if __name__ == "__main__":
    d = os.path.join(ROOT, FIRE)
    names = sorted((f for f in os.listdir(d) if f.lower().endswith(".png") and not f.startswith(".")), key=nat)
    frames = [flame(Image.open(os.path.join(d, f)).convert("RGBA")) for f in names]
    bb = [f.getbbox() for f in frames]
    box = (min(b[0] for b in bb), min(b[1] for b in bb), max(b[2] for b in bb), max(b[3] for b in bb))
    frames = [f.crop(box) for f in frames]
    w, h = frames[0].size
    # Le point des pieds : le milieu du bas. La taille au repos est celle de toute la flamme : c'est elle qu'on étire.
    text = "; La flamme des monstres à aura, tirée du pack « Legacy Collection » par tools/rpg/convertir_aura.py.\n" \
           "; Format : voir games/pixel/PxPack.kt. Ne pas retoucher à la main ce qui se refait par le script.\n\n" + \
           encode("aura_flame", frames, w // 2, h, w, h)
    with open(os.path.join(OUT, "pack_aura.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print("pack_aura.txt : %d images de %d x %d, %d Ko" % (len(frames), w, h, len(text) // 1024))
    if SHEET:
        sheet = Image.new("RGBA", ((w + 2) * len(frames), h), (40, 60, 40, 255))
        for i, f in enumerate(frames):
            sheet.alpha_composite(f, (i * (w + 2), 0))
        sheet.resize((sheet.width * 2, sheet.height * 2), Image.NEAREST).save(SHEET)
