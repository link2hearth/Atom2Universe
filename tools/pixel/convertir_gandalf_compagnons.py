"""Les compagnons du style « Nouveaux dessins » de l'Aventure, tirés du pack GandalfHardcore.

Dans l'ordre de RpgAlly (numéros du catalogue des animations) : la villageoise (064, et 063 avec sa lanterne),
le guerrier (065), la servante d'armes (066), le magicien (070) et l'archer (062), plus sa flèche.
Écrit `assets/pixel/personnages/gandalf_compagnons.txt` : `gc_<clé>_<idle|run|act>`, tournés vers la droite, avec un
cadre et un point des pieds communs à toutes les animations d'un compagnon (les deux tenues de la villageoise
partagent les leurs : passer de l'une à l'autre ne la fait pas bouger). Qui n'a pas de geste dans le pack n'en a
pas ici : le jeu garde alors son repos.

Et les familiers, dans l'ordre de RpgPet (un par monde) : le chien (092, Prairie), le renard (093, Forêt), le feu
follet (094, Grotte), la sorcière volante (006, Désert), le Krampus (041, Forteresse enneigée : un démon de l'hiver)
et la dame vampire (056, Enfers). `gc_<clé>_idle`, plus `gc_<clé>_run` pour ceux qui ont une marche (le chien, le
renard, la dame vampire ; le Krampus n'a qu'un repos : sa marche est ce repos qui se balance).

    python tools/pixel/convertir_gandalf_compagnons.py
"""
import os
import sys

from PIL import Image, ImageOps

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pxpack  # noqa: E402

PACK = r"C:\Users\link2\Downloads\Pixels\GandalfHardcore"
LADY = os.path.join(PACK, "GandalfHardcore Female Pixel Art Character")


def row(r, n, first=0):
    """n cases de la rangée r, à partir de la case first."""
    return [(c, r) for c in range(first, first + n)]


def flat(first, last, cols):
    """Les images first à last d'une planche lue de gauche à droite puis de haut en bas."""
    return [(i % cols, i // cols) for i in range(first, last + 1)]


# Un groupe partage son cadre et ses pieds. Chaque tenue : (clé, planche, largeur de case, à retourner, {animation: cases}).
# Dans le pack, la villageoise, le guerrier et la servante regardent à gauche ; le magicien et l'archer à droite.
GROUPS = [
    [("lady", os.path.join(LADY, "Female Medieval Pixel Art character.png"), 64, True, dict(idle=row(0, 5), run=row(2, 8))),
     ("ladylit", os.path.join(LADY, "Female Medieval Pixel Art character Lantern.png"), 64, True, dict(idle=row(0, 5), run=row(2, 8)))],
    # Le guerrier l'épée à la main : repos (rangée 7), course (9), coup d'épée avec son croissant (14). Cases de 80 px.
    [("warrior", os.path.join(PACK, "GandalfHardcore FREE Warrior", "GandalfHardcore Warrior.png"), 80, True,
      dict(idle=row(7, 5), run=row(9, 8), act=row(14, 6)))],
    # La servante en bleu : repos, marche l'épée levée, coup d'épée (mêmes images que tools/pixel/convertir_gandalf_ennemis.py).
    [("maid", os.path.join(PACK, "GandalfHardcore Maid Character 3 Combat", "Maid Combat Sheet blue.png"), 64, True,
      dict(idle=flat(0, 4, 10), run=flat(26, 33, 10), act=flat(10, 16, 10)))],
    # Étiquettes de « Wizard character.ase » : Idle 0-4, Walk 5-10, Simple Attack 25-36 (planche de 6 colonnes).
    [("wizard", os.path.join(PACK, "GandalfHardcore Wizard", "Black Wizard sheet.png"), 64, False,
      dict(idle=flat(0, 4, 6), run=flat(5, 10, 6), act=flat(25, 36, 6)))],
    # L'archer : repos (rangée 0), tir (1), course (2).
    [("archer", os.path.join(PACK, "GandalfHardcore Archer", "GandalfHardcore Archer sheet.png"), 64, False,
      dict(idle=row(0, 5), run=row(2, 8), act=row(1, 11)))],
]
PET = os.path.join(PACK, "GandalfHardcore Pet companion")
# Les familiers : chacun son cadre et ses pieds. La case est (largeur, hauteur). Dans le pack, la sorcière, le Krampus
# et la dame vampire regardent à gauche ; le chien et le renard à droite ; le feu follet est de face (celui qui a un
# contour noir, comme tous les autres dessins). « bob » : le repos qui se balance, pour qui n'a pas de marche.
PETS = [
    [("dog", os.path.join(PET, "GandalfHardcore doggy sheet.png"), (32, 32), False, dict(idle=row(0, 5), run=row(1, 6)))],
    [("fox", os.path.join(PET, "GandalfHardcore fox.png"), (32, 32), False, dict(idle=row(0, 5), run=row(1, 6)))],
    [("wisp", os.path.join(PET, "Wisp with outline.png"), (32, 32), False, dict(idle=row(0, 5)))],
    # La sorcière volante, sa tenue alternative : les deux premières images de son vol (rangée 0, son choix du 23/11) ;
    # le reste du vol, ses sorts (1) et sa mort (2) ne servent pas.
    [("witch", os.path.join(PACK, "GandalfHardcore Pixel Art Enemies", "Flying Witch sheet.png"), (64, 64), True,
      dict(idle=row(0, 2)))],
    # La sorcière qui chevauche son balai (pack 2), habillée puis dénudée : ses deux premières tenues à la taverne,
    # avant la volante ; elles regardent déjà à droite.
    [("witchb", os.path.join(PACK, "GandalfHardcore characters pack 2", "Witch with broom.png"), (64, 64), False,
      dict(idle=row(0, 16))),
     ("witchbare", os.path.join(PACK, "GandalfHardcore characters pack 2", "Witch with broom bare.png"), (64, 64), False,
      dict(idle=row(0, 16)))],
    [("krampus", os.path.join(PACK, "GandalfHardcore Hell Asset Pack 32x32", "GandalfHardcore The Damned Enemies and NPCs",
                              "Krampus.png"), (64, 80), True, dict(idle=row(0, 6), run="bob"))],
    # Étiquettes de « GandalfHardcore Vampire Lady.ase » : idle 0-4, walk 5-12 ; la 14e case est son portrait.
    [("vampire", os.path.join(PACK, "GandalfHardcore Vampire Lady v2", "GandalfHardcore Vampire Lady v2.png"), (64, 64), True,
      dict(idle=flat(0, 4, 14), run=flat(5, 12, 14)))],
]
ARROW = os.path.join(PACK, "GandalfHardcore Archer", "arrow.png")
CELL_H = 64
# Le balancement d'une marche inventée : de combien de pixels le corps monte, image après image.
BOB = [0, 1, 2, 1]


def frames(path, cell, cells, flip):
    cw, ch = cell if isinstance(cell, tuple) else (cell, CELL_H)
    sheet = Image.open(path).convert("RGBA")
    out = [sheet.crop((c * cw, r * ch, (c + 1) * cw, (r + 1) * ch)) for c, r in cells]
    return [ImageOps.mirror(f) for f in out] if flip else out


def bobbed(idle):
    """Une marche tirée d'un repos : deux tours du repos, le corps qui monte et descend d'un ou deux pixels."""
    out = []
    for i in range(len(idle) * 2):
        f = Image.new("RGBA", idle[0].size)
        f.paste(idle[i % len(idle)], (0, -BOB[i % len(BOB)]))
        out.append(f)
    return out


def drawn_of(looks):
    drawn = {}
    for k, path, cell, flip, anims in looks:
        d = {a: frames(path, cell, cells, flip) for a, cells in anims.items() if cells != "bob"}
        for a, cells in anims.items():
            if cells == "bob":
                d[a] = bobbed(d["idle"])
        drawn[k] = d
    return drawn


def box_of(images):
    boxes = [b for b in (im.getchannel("A").point(lambda a: 255 if a > 8 else 0).getbbox() for im in images) if b]
    return min(b[0] for b in boxes), min(b[1] for b in boxes), max(b[2] for b in boxes), max(b[3] for b in boxes)


def main():
    parts = []
    for looks in GROUPS + PETS:
        drawn = drawn_of(looks)
        box = box_of([f for anims in drawn.values() for fs in anims.values() for f in fs])
        # Le repos de la première tenue : ses pieds et son milieu servent à tout le groupe.
        first = looks[0][0]
        rest = box_of(drawn[first]["idle"][:1])
        feet = box_of(drawn[first]["idle"])[3]
        ax, ay = (rest[0] + rest[2]) // 2 - box[0], feet - box[1]
        for k, anims in drawn.items():
            for a, fs in anims.items():
                head, body = pxpack.encode("gc_%s_%s" % (k, a), [f.crop(box) for f in fs], ax, ay).split("\n", 1)
                fields = head.split()
                fields[6], fields[7] = str(rest[2] - rest[0]), str(feet - rest[1])  # sa taille au repos
                parts.append(" ".join(fields) + "\n" + body)
        print("%-8s cadre %dx%d, repos %dx%d, %s" % (first, box[2] - box[0], box[3] - box[1], rest[2] - rest[0], feet - rest[1],
                                                    {k: {a: len(fs) for a, fs in anims.items()} for k, anims in drawn.items()}))
        if first == "lady":
            # Où est la flamme de la lanterne, par rapport à ses pieds : le jaune vif de la tenue à lanterne.
            lit = drawn["ladylit"]["idle"][0]
            glow = [(x, y) for y in range(lit.height) for x in range(lit.width)
                    if (lambda p: p[3] > 8 and p[0] > 200 and p[1] > 150 and p[2] < 120)(lit.getpixel((x, y)))]
            print("lanterne : %d px devant ses pieds, %d px au-dessus (RpgScene.LADY_LAMP_X / LADY_LAMP_UP)" %
                  (sum(x for x, _ in glow) // len(glow) - (rest[0] + rest[2]) // 2, feet - sum(y for _, y in glow) // len(glow)))
    # La flèche de l'archer, pointe à droite, ancrée en son milieu.
    arrow = Image.open(ARROW).convert("RGBA")
    arrow = arrow.crop(box_of([arrow]))
    solid = [x for x in range(arrow.width) if arrow.getpixel((x, arrow.height // 2))[3] > 8]
    print("flèche %dx%d (vérifier à l'œil que la pointe est à droite)" % arrow.size)
    parts.append(pxpack.encode("gc_arrow", [arrow], arrow.width // 2, arrow.height // 2 + 1))
    kb = pxpack.write("personnages/gandalf_compagnons",
                      ["Les compagnons du pack GandalfHardcore (style « Nouveaux dessins » de l'Aventure).",
                       "Fait par tools/pixel/convertir_gandalf_compagnons.py : ne pas modifier à la main.",
                       "gc_<compagnon>_<idle|run|act>, regardent à droite ; lady = la villageoise, ladylit = avec sa lanterne,",
                       "warrior = le guerrier, maid = la servante d'armes, wizard = le magicien, archer = l'archer, gc_arrow = sa flèche.",
                       "Familiers (gc_<clé>_<idle|run>, regardent à droite) : dog, fox, wisp, witch (witchb, witchbare : ses autres tenues), krampus, vampire."], parts)
    print("gandalf_compagnons.txt : %d Ko, %d dessins" % (kb, len(parts)))


if __name__ == "__main__":
    main()
