"""Range les effets du « Super Pixel Effects Gigapack (Free Version) » dans la bibliothèque pixel commune.

    python -I tools/pixel/convertir_gigapack.py "<dossier du Gigapack>" ["<dossier des planches d'aperçu>"]

Écrit app/src/main/assets/pixel/effets/<famille>.txt, au format de games/pixel/PxPack.kt : un fichier par famille
(explosions, sorts, feu…), un dessin par effet, sous le nom qu'il porte dans le pack (« epic_explosion_001 »).
Côté jeu, on les demande par PxLibrary (games/pixel/PxLibrary.kt).

- On prend la petite taille de chaque effet (« small ») : c'est celle de nos écrans pixel.
- Le point d'ancrage de chaque dessin est le centre de l'image d'origine : poser l'effet en (x, y) le centre là.
- Laissés de côté : les mots animés en anglais (GAME OVER, BONUS, 1st, 2nd…), puisque rien n'est écrit en dur
  dans une seule langue.

Licence (Will Tice / unTied Games) : utilisable dans un jeu, avec son nom dans les remerciements (page À propos) ;
pas de redistribution du pack lui-même.
"""
import os
import re
import sys
from PIL import Image, ImageDraw

GIGA = sys.argv[1]
SHEETS = sys.argv[2] if len(sys.argv) > 2 else None
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "app", "src", "main", "assets", "pixel", "effets")
ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&()*+,-/:<=>?[]^_{|}"

# Dossier du pack -> (fichier de la bibliothèque, ce qu'il contient).
FAMILIES = [
    ("Explosions", "explosions", "Les explosions"),
    ("Impacts", "impacts", "Les impacts de coups et de tirs"),
    ("Fire", "feu", "Les feux en boucle"),
    ("Lightning", "eclairs", "Les éclairs et les arcs électriques"),
    ("Smoke Bursts", "fumee", "Les bouffées de fumée"),
    ("Splatters", "eclaboussures", "Les éclaboussures"),
    ("Fantasy Spells", "sorts", "Les sorts et les états (soin, poison, hâte…)"),
    ("Magic Bursts", "eclats_magiques", "Les gerbes (étincelles, pièces, cœurs, bulles, feux d'artifice)"),
    ("Sci-fi", "scifi", "La science-fiction (tirs, charge, téléportation, électrocardiogramme)"),
    ("Symbols", "symboles", "Les symboles animés (alerte, couronne, rangs, réussite…)"),
]
# Les mots en anglais : pas dans la bibliothèque.
SKIP = re.compile(r"_text_|symbol_place_")
# Déjà dans effets/auras.txt (tools/rpg/convertir_aura.py), ramenés à des couleurs repères que le jeu remplace :
# aura_fire_a, aura_fire_b, aura_sparkle, aura_bolt. On ne les range pas une seconde fois.
DEJA = {"fire_looping_003A", "fire_looping_004A", "status_sparkling_001", "lightning_aura_002"}


def nat(s):
    return [int(t) if t.isdigit() else t.lower() for t in re.split(r"(\d+)", s)]


def load(folder):
    names = sorted((f for f in os.listdir(folder) if f.lower().endswith(".png") and not f.startswith(".")), key=nat)
    return [Image.open(os.path.join(folder, f)).convert("RGBA") for f in names]


def encode(name, frames, ax, ay):
    """Le texte d'un dessin : en-tête, palette, lignes (voir PxPack)."""
    colors = []
    for f in frames:
        for _, p in f.getcolors(f.width * f.height):
            if p[3] >= 128 and p[:3] not in colors:
                colors.append(p[:3])
    if len(colors) > len(ALPHABET):
        raise SystemExit("%s : trop de couleurs (%d)" % (name, len(colors)))
    letter = {c: ALPHABET[i] for i, c in enumerate(colors)}
    w, h = frames[0].size
    lines = ["@%s %d %d %d %d %d %d %d 0" % (name, len(frames), w, h, ax, ay, w, h),
             "~" + " ".join("%02x%02x%02x" % c for c in colors)]
    for f in frames:
        px = f.load()
        for y in range(h):
            row, run, last = [], 0, None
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


def sheet(title, drawings, path):
    """Une planche d'aperçu : une ligne par effet, son nom puis ses images (une sur deux au-delà de 16)."""
    rows = []
    for name, frames in drawings:
        step = max(1, len(frames) // 16)
        rows.append((name, len(frames), frames[::step][:16]))
    scale, label = 2, 250
    width = label + max(sum(f.width * scale + 4 for f in fr) for _, _, fr in rows)
    height = 24 + sum(max(fr[0].height * scale, 14) + 6 for _, _, fr in rows)
    out = Image.new("RGBA", (width, height), (34, 38, 52, 255))
    d = ImageDraw.Draw(out)
    d.text((6, 6), title, fill=(255, 255, 255, 255))
    y = 24
    for name, count, fr in rows:
        h = max(fr[0].height * scale, 14)
        d.text((6, y + h // 2 - 6), "%s (%d)" % (name, count), fill=(210, 220, 235, 255))
        x = label
        for f in fr:
            out.alpha_composite(f.resize((f.width * scale, f.height * scale), Image.NEAREST), (x, y))
            x += f.width * scale + 4
        y += h + 6
    out.save(path)


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    if SHEETS:
        os.makedirs(SHEETS, exist_ok=True)
    total = 0
    for folder, file, what in FAMILIES:
        parts, drawings = [], []
        root = os.path.join(GIGA, "PNG", folder)
        for effect in sorted(os.listdir(root), key=nat):
            if SKIP.search(effect) or effect in DEJA:
                continue
            small = [v for v in os.listdir(os.path.join(root, effect)) if "_small_" in v]
            if len(small) != 1:
                raise SystemExit("%s : une seule petite taille attendue, trouvé %s" % (effect, small))
            frames = load(os.path.join(root, effect, small[0]))
            cw, ch = frames[0].size
            bb = [f.getbbox() for f in frames if f.getbbox()]
            box = (min(b[0] for b in bb), min(b[1] for b in bb), max(b[2] for b in bb), max(b[3] for b in bb))
            frames = [f.crop(box) for f in frames]
            parts.append(encode(effect, frames, cw // 2 - box[0], ch // 2 - box[1]))
            drawings.append((effect, frames))
        text = "; %s du « Super Pixel Effects Gigapack » (Will Tice / unTied Games), rangés par tools/pixel/convertir_gigapack.py.\n" \
               "; Format : voir games/pixel/PxPack.kt ; l'ancrage est le centre de l'effet. Ne pas retoucher à la main.\n\n" % what \
               + "\n".join(parts)
        with open(os.path.join(OUT, file + ".txt"), "w", encoding="utf-8", newline="\n") as f:
            f.write(text)
        total += len(parts)
        print("%s.txt : %d effets, %d Ko" % (file, len(parts), len(text) // 1024))
        if SHEETS:
            sheet("%s  -  pixel/effets/%s.txt" % (what, file), drawings, os.path.join(SHEETS, file + ".png"))
    print("%d effets en tout" % total)
