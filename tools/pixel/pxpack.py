"""Ce que partagent les outils de la bibliothèque pixel : écrire et relire le format de games/pixel/PxPack.kt,
et fabriquer une planche d'aperçu où chaque dessin porte son nom."""
import os
import re
from PIL import Image, ImageDraw

ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&()*+,-/:<=>?[]^_{|}"
# Au-delà d'une couleur par lettre, la palette s'écrit « ~~ » et chaque pixel en deux lettres (PxPack.MAX_COLORS : un
# pixel tient sur un octet dans le jeu).
MAX_COLORS = 255
# app/src/main/assets/pixel : la racine de la bibliothèque.
LIBRARY = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "app", "src", "main", "assets", "pixel"))


def nat(s):
    """Pour trier « frame2 » avant « frame10 »."""
    return [int(t) if t.isdigit() else t.lower() for t in re.split(r"(\d+)", s)]


def reduce_colors(frames, limit=len(ALPHABET)):
    """Pas plus de [limit] couleurs : les plus rares rejoignent leur voisine la plus proche."""
    count = {}
    for f in frames:
        for n, p in f.getcolors(f.width * f.height):
            if p[3] >= 128:
                count[p[:3]] = count.get(p[:3], 0) + n
    if len(count) <= limit:
        return frames, list(count), 0
    keep = sorted(count, key=lambda c: -count[c])[:limit]
    near = {c: min(keep, key=lambda q: 2 * (q[0] - c[0]) ** 2 + 4 * (q[1] - c[1]) ** 2 + 3 * (q[2] - c[2]) ** 2) for c in count}
    out = []
    for f in frames:
        f = f.copy()
        f.putdata([near[p[:3]] + (255,) if p[3] >= 128 else (0, 0, 0, 0) for p in f.getdata()])
        out.append(f)
    return out, keep, len(count)


def encode(name, frames, ax, ay, rest=None, limit=len(ALPHABET)):
    """Le texte d'un dessin : en-tête, palette, lignes. [rest] : (largeur, hauteur) du personnage au repos ; par
    défaut, toute l'image. [limit] : le plus de couleurs gardées (jusqu'à MAX_COLORS : au-delà de len(ALPHABET), deux
    lettres par pixel)."""
    frames, colors, _ = reduce_colors(frames, min(limit, MAX_COLORS))
    pairs = len(colors) > len(ALPHABET)
    n = len(ALPHABET)
    letter = {c: (ALPHABET[i // n] + ALPHABET[i % n] if pairs else ALPHABET[i]) for i, c in enumerate(colors)}
    w, h = frames[0].size
    rw, rh = rest or (w, h)
    lines = ["@%s %d %d %d %d %d %d %d 0" % (name, len(frames), w, h, ax, ay, rw, rh),
             ("~~" if pairs else "~") + " ".join("%02x%02x%02x" % c for c in colors)]
    for f in frames:
        data = list(f.getdata())
        for y in range(h):
            row, run, last = [], 0, None
            for p in data[y * w:(y + 1) * w]:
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


def write(rel, comment, parts):
    """Écrit le fichier `rel` de la bibliothèque (par exemple « effets/explosions ») ; rend son poids en Ko."""
    path = os.path.join(LIBRARY, rel + ".txt")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    text = "".join("; %s\n" % line for line in comment) + "\n" + "\n".join(parts)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    return len(text) // 1024


def zones(text, zone_of):
    """Le dessin `<nom>_zones` d'un dessin déjà écrit ([text], rendu par encode) : même taille, même ancrage, et pour
    chaque pixel plein la couleur `00000N` de sa zone. zone_of(image, x, y) rend N (0 : aucune zone). Le jeu repeint
    alors zone par zone (PxPack.zoned) : la cire d'une bougie sans sa flamme."""
    head = text.split("\n", 1)[0].split()
    (name, frames), = parse(text)
    out = []
    for f in frames:
        z = Image.new("RGBA", f.size)
        for y in range(f.height):
            for x in range(f.width):
                n = zone_of(f, x, y) if f.getpixel((x, y))[3] else 0
                if n:
                    z.putpixel((x, y), (0, 0, n, 255))
        out.append(z)
    body = encode(name + "_zones", out, int(head[4]), int(head[5]))
    return "\n".join(["@%s_zones %s" % (name, " ".join(head[1:]))] + body.split("\n")[1:])


def read(path):
    """Relit un fichier au format PxPack : une liste de (nom, images)."""
    return parse(open(path, encoding="utf-8").read())


def parse(text):
    out = []
    lines = text.split("\n")
    i = 0
    while i < len(lines):
        if not lines[i].startswith("@"):
            i += 1
            continue
        head = lines[i].split()
        count, w, h = int(head[1]), int(head[2]), int(head[3])
        pairs = lines[i + 1].startswith("~~")
        colors = [tuple(int(c[k:k + 2], 16) for k in (0, 2, 4)) + (255,) for c in lines[i + 1].lstrip("~").split()]
        n = len(ALPHABET)
        table = {(ALPHABET[k // n] + ALPHABET[k % n] if pairs else ALPHABET[k]): c for k, c in enumerate(colors)}
        i += 2
        frames = []
        for _ in range(count):
            data = []
            for y in range(h):
                run = 0
                row = []
                line = lines[i + y].strip("\r")
                j = 0
                while j < len(line):
                    ch = line[j]
                    j += 1
                    if ch.isdigit():
                        run = run * 10 + int(ch)
                        continue
                    if pairs and ch != ".":
                        ch += line[j]
                        j += 1
                    row += [table.get(ch, (0, 0, 0, 0))] * (run or 1)
                    run = 0
                data += (row + [(0, 0, 0, 0)] * w)[:w]
            i += h
            im = Image.new("RGBA", (w, h))
            im.putdata(data)
            frames.append(im)
        out.append((head[0][1:], frames))
    return out


def sheet(title, drawings, path, shown=12, page=1500):
    """Des planches d'aperçu : chaque dessin avec son nom au-dessus et ses premières images. Une planche trop haute
    continue dans `<path>_2.png`, `_3`…"""
    blocks = []
    for name, frames in drawings:
        step = max(1, -(-len(frames) // shown))
        fr = frames[::step][:shown]
        scale = 2 if fr[0].width <= 200 else 1
        while len(fr) > 1 and sum(f.width * scale + 4 for f in fr) > 1800:
            fr = fr[:-1]
        blocks.append(("%s   (%d image%s, %d x %d)" % (name, len(frames), "s" if len(frames) > 1 else "", frames[0].width, frames[0].height), fr, scale))
    pages, cur, y = [], [], 26
    for b in blocks:
        hh = 16 + b[1][0].height * b[2] + 10
        if cur and y + hh > page:
            pages.append(cur)
            cur, y = [], 26
        cur.append(b)
        y += hh
    pages.append(cur)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    for n, blocks in enumerate(pages):
        width = max(700, 12 + max(sum(f.width * s + 4 for f in fr) for _, fr, s in blocks))
        height = 26 + sum(16 + fr[0].height * s + 10 for _, fr, s in blocks)
        out = Image.new("RGBA", (width, height), (34, 38, 52, 255))
        d = ImageDraw.Draw(out)
        d.text((6, 6), title + ("" if len(pages) == 1 else "   (%d / %d)" % (n + 1, len(pages))), fill=(255, 255, 255, 255))
        y = 26
        for label, fr, s in blocks:
            d.text((6, y), label, fill=(170, 200, 255, 255))
            x = 6
            for f in fr:
                out.alpha_composite(f.resize((f.width * s, f.height * s), Image.NEAREST), (x, y + 16))
                x += f.width * s + 4
            y += 16 + fr[0].height * s + 10
        out.save(path + ("" if n == 0 else "_%d" % (n + 1)) + ".png")
    return len(pages)
