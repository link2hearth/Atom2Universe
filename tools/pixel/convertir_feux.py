"""Le feu de camp des paysages de l'Aventure : les flammes du « Pixel fire asset pack v1.2 » (devkidd, libre, sans
attribution obligatoire) posées sur les bûches de notre ancien feu (`prop_fire`, personnages/academie).

    python -I tools/pixel/convertir_feux.py "<Pixel fire asset pack v1.2>" [apercu.gif]

Écrit objets/feux.txt (format de games/pixel/PxPack.kt) :
    camp_fire          les 8 images de la flamme « floored » rouge (FLAME), derrière les bûches, ancrée au milieu du bas ;
    camp_fire_<teinte> la même flamme dans les autres couleurs du pack (COLORS) : bleue dans la Grotte, verte dans la Forêt.

Les bûches sont les pixels de bois du bas de prop_fire, pris dans l'image où la flamme ne les cache pas.
Avec un second argument, écrit aussi un aperçu GIF agrandi des flammes candidates (CANDIDATES) sur les bûches.
"""
import colorsys
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pxpack  # noqa: E402

FLOORED = "Pixel Fire Asset Pack Floored"
COLOR = "fire asset red floored"
# Les autres couleurs : suffixe du nom -> dossier du pack.
COLORS = {"blue": "fire asset blue floored", "green": "fire asset green floored", "purple": "fire asset purple floored",
          "white": "fire asset white floored", "yellow": "fire asset yellow floored"}
# La flamme retenue (groupe - variante du pack) : large et basse, comme un feu de bois.
FLAME = (4, 5)
CANDIDATES = [(4, 5), (4, 1), (4, 2), (4, 4), (6, 5)]
# Le bas de la flamme s'enfonce de tant de pixels derrière le haut des bûches.
SINK = 4
# Le dessous des bûches : sur combien de rangées du bas les trous entre elles se remplissent, et de quelle ombre.
GAP_ROWS = 2
GAP = (26, 16, 14, 255)
# Sa retouche dans Paint (24/11) : les 8 images du feu rouge côte à côte, fond magenta. Il a coupé EDIT_CUT rangées
# sous les bûches et rempli de brun les trous entre elles sur les EDIT_ROWS rangées d'au-dessus : celles-là sont
# reprises telles quelles de sa première image, pour toutes les couleurs.
EDIT = os.path.join(os.path.dirname(pxpack.LIBRARY), "..", "..", "..", "..", "..", "Documents NON commit du projet",
                    "Atom2Universe", "idle_rpg", "feux", "a_editer", "feu_8_images.png")
EDIT_ROWS = 2
EDIT_CUT = 2


def flame(root, group, variant, color=COLOR):
    d = os.path.join(root, FLOORED, color, "Group %d - %d" % (group, variant))
    frames = []
    k = 1
    while os.path.exists(os.path.join(d, "Group %d - %d_%d.png" % (group, variant, k))):
        frames.append(Image.open(os.path.join(d, "Group %d - %d_%d.png" % (group, variant, k))).convert("RGBA"))
        k += 1
    return frames


def wood(p):
    """Un pixel de bûche : un brun ou un beige peu saturé, ou le noir du contour (la flamme n'a ni l'un ni l'autre)."""
    h, s, v = colorsys.rgb_to_hsv(p[0] / 255, p[1] / 255, p[2] / 255)
    return v < .1 or (10 <= h * 360 <= 36 and s <= .68)


def logs():
    """Les bûches de l'ancien feu : dans le bas de ses images, chaque pixel de bois vu dans au moins une (la flamme
    passe devant tantôt l'une, tantôt l'autre)."""
    (old,) = [f for n, f in pxpack.read(os.path.join(pxpack.LIBRARY, "personnages", "academie.txt")) if n == "prop_fire"]
    w, h = old[0].size
    out = Image.new("RGBA", (w, h))
    for y in range(h * 3 // 5, h):
        for x in range(w):
            for f in old:
                p = f.getpixel((x, y))
                if p[3] and wood(p):
                    out.putpixel((x, y), p)
                    break
    return out.crop(out.getbbox())


def flatten(wood):
    """Le dessous des bûches mis à plat (sans lui, le feu a l'air de flotter) : leur dernière rangée de pixels part, et
    sur les GAP_ROWS rangées du bas, les trous entre les bûches se remplissent d'ombre, du premier pixel de bois au
    dernier de la rangée."""
    wood = wood.crop((0, 0, wood.width, wood.height - 1))
    px = wood.load()
    for y in range(wood.height - GAP_ROWS, wood.height):
        xs = [x for x in range(wood.width) if px[x, y][3]]
        if not xs:
            continue
        for x in range(xs[0], xs[-1] + 1):
            if not px[x, y][3]:
                px[x, y] = GAP
    return wood


def retouch(wood, fw):
    """Les bûches telles qu'il les a retouchées ([EDIT]) ; [fw] : la largeur de la flamme (celle d'une image)."""
    wood = wood.crop((0, 0, wood.width, wood.height - EDIT_CUT))
    if not os.path.exists(EDIT):
        return wood
    edit = Image.open(EDIT).convert("RGB")
    x0 = (max(fw, wood.width) - wood.width) // 2
    px = wood.load()
    for k in range(EDIT_ROWS):
        y = wood.height - EDIT_ROWS + k
        for x in range(wood.width):
            c = edit.getpixel((x0 + x, edit.height - EDIT_ROWS + k))
            px[x, y] = (0, 0, 0, 0) if c == (255, 0, 255) else c + (255,)
    return wood


def compose(frames, wood):
    """La flamme derrière les bûches, toutes les images dans la même boîte."""
    box = None
    for f in frames:
        b = f.getbbox()
        box = b if box is None else (min(box[0], b[0]), min(box[1], b[1]), max(box[2], b[2]), max(box[3], b[3]))
    frames = [f.crop(box) for f in frames]
    fw, fh = frames[0].size
    wood = retouch(flatten(wood), fw)
    w = max(fw, wood.width)
    h = fh - SINK + wood.height
    out = []
    for f in frames:
        im = Image.new("RGBA", (w, h))
        im.alpha_composite(f, ((w - fw) // 2, 0))
        im.alpha_composite(wood, ((w - wood.width) // 2, h - wood.height))
        out.append(im)
    return out


def main():
    root = sys.argv[1]
    wood = logs()
    frames = compose(flame(root, *FLAME), wood)
    w, h = frames[0].size
    texts = [pxpack.encode("camp_fire", frames, w // 2, h - 1)]
    for suffix, folder in COLORS.items():
        tinted = compose(flame(root, *FLAME, color=folder), wood)
        texts.append(pxpack.encode("camp_fire_" + suffix, tinted, tinted[0].width // 2, tinted[0].height - 1))
    kb = pxpack.write("objets/feux", ["Le feu de camp des paysages de l'Aventure : flammes du « Pixel fire asset pack v1.2 » (devkidd),",
                                      "bûches de prop_fire. Écrit par tools/pixel/convertir_feux.py, ne pas retoucher à la main."], texts)
    print("camp_fire", w, "x", h, len(frames), "images,", kb, "Ko")
    if len(sys.argv) > 2:
        # L'aperçu : chaque candidate côte à côte, agrandie six fois, sur un fond d'herbe sombre.
        sets = [compose(flame(root, *c), wood) for c in CANDIDATES]
        cw = max(s[0].width for s in sets) + 6
        ch = max(s[0].height for s in sets) + 6
        gif = []
        for i in range(8):
            im = Image.new("RGBA", (cw * len(sets), ch), (38, 58, 38, 255))
            for k, s in enumerate(sets):
                f = s[i % len(s)]
                im.alpha_composite(f, (k * cw + (cw - f.width) // 2, ch - 3 - f.height))
            gif.append(im.resize((im.width * 6, im.height * 6), Image.NEAREST).convert("RGB"))
        gif[0].save(sys.argv[2], save_all=True, append_images=gif[1:], duration=110, loop=0)


if __name__ == "__main__":
    main()
