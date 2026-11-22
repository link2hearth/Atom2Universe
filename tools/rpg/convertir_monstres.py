"""Les animations en plus des monstres des mondes (marche, attaque, mort), tirées du pack Legacy Collection.

    python -I tools/rpg/convertir_monstres.py "<dossier Assets du pack>" "<planche du nécromancien>" ["<dossier où poser les planches de contrôle>"]

La planche du nécromancien (« Necromancer_creativekind-Sheet.png », cases de 160 × 128, une animation par ligne) donne
un monstre entier : `necro` (son repos), `necro_walk`, trois coups, `necro_hurt`, `necro_death`.

Écrit app/src/main/assets/pixel/personnages/monstres_animes.txt (format : games/pixel/PxPack.kt). Le dessin de base de chaque monstre
reste dans personnages/aventure_heros_et_monstres.txt (convertir_pack.py) ; ici s'ajoutent `<nom>_idle`, `_walk`, `_attack`, `_death`.
Ce que le pack ne donne pas est fabriqué d'après le dessin de base : une marche à petits sauts ([hop]), un bond
vers le héros ([lunge]), et la mort ([flatten] : il s'écrase au sol, puis s'efface ; aucun monstre du pack n'en a).
Les rôles (quelle animation pour quoi, l'image où le coup porte) se règlent dans RpgArt.kt (Cast).
"""
import os
import sys
from PIL import Image

ROOT = sys.argv[1]
NECRO = sys.argv[2]
SHOW = sys.argv[3] if len(sys.argv) > 3 else None
sys.argv = [sys.argv[0], ROOT]
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from convertir_pack import encode, frames_of, OUT, GC, M, T, WP  # noqa: E402


def padded(frames, left, top, right, bottom):
    out = []
    for f in frames:
        c = Image.new("RGBA", (f.width + left + right, f.height + top + bottom))
        c.alpha_composite(f, (left, top))
        out.append(c)
    return out


def moved(frames, steps):
    """Les images posées l'une après l'autre aux décalages [steps] (dx, dy) ; la toile s'agrandit de ce qu'il faut."""
    l = max(0, -min(s[0] for s in steps))
    r = max(0, max(s[0] for s in steps))
    t = max(0, -min(s[1] for s in steps))
    b = max(0, max(s[1] for s in steps))
    out = []
    for i, (dx, dy) in enumerate(steps):
        f = frames[i % len(frames)]
        c = Image.new("RGBA", (f.width + l + r, f.height + t + b))
        c.alpha_composite(f, (l + dx, t + dy))
        out.append(c)
    return out, (l, t)


def hop(frames, height=3):
    """Une marche pour qui n'a qu'une pose : de petits sauts sur place (la bande le fait avancer)."""
    n = max(4, len(frames))
    prof = [0, .7, 1, .7]
    return moved(frames, [(0, -round(height * prof[i % 4])) for i in range(n)])


def lunge(frames, face, reach=9, dive=0):
    """Un coup pour qui n'en a pas : il recule un peu, bondit vers le héros (et plonge de [dive], pour qui vole), revient.
    Le coup porte à la quatrième image."""
    prof = [0, -.3, .55, 1, .6, .2]
    return moved(frames, [(round(face * reach * p), round(dive * max(0, p))) for p in prof])


def flatten(frame, drop=0):
    """La mort : il tombe de [drop] lignes (qui vole), s'écrase sur ses pieds en s'élargissant, puis s'efface en pointillé."""
    box = frame.getbbox()
    body = frame.crop(box)
    w, h = body.size
    wide = round(w * 1.35) + 2
    out = []
    shapes = [(1, 1), (1.1, .72), (1.22, .48), (1.32, .3)]
    for i, (kw, kh) in enumerate(shapes + [shapes[-1]] * 3):
        nw, nh = max(1, round(w * kw)), max(1, round(h * kh))
        small = body.resize((nw, nh), Image.NEAREST)
        c = Image.new("RGBA", (wide, h + drop))
        fall = round(drop * min(1, i / 3) ** 2)
        c.alpha_composite(small, ((wide - nw) // 2, h - nh + fall))
        gone = i - len(shapes) + 1
        if gone > 0:
            px = c.load()
            for y in range(c.height):
                for x in range(c.width):
                    if (x * 7 + y * 13 + (x * y) % 5) % 4 < gone:
                        px[x, y] = (0, 0, 0, 0)
        out.append(c)
    return out


def part(name, frames, rest=None, shift=(0, 0)):
    """Le texte d'une animation : le point des pieds est le milieu du bas de sa première image (ou de [rest], décalé de [shift])."""
    bb = [f.getbbox() for f in frames if f.getbbox()]
    box = (min(b[0] for b in bb), min(b[1] for b in bb), max(b[2] for b in bb), max(b[3] for b in bb))
    r = rest or frames[0].getbbox()
    r = (r[0] + shift[0], r[1] + shift[1], r[2] + shift[0], r[3] + shift[1])
    crop = [f.crop(box) for f in frames]
    ax, ay = (r[0] + r[2]) // 2 - box[0], r[3] - box[1]
    DONE.append((name, crop, ax, ay))
    return encode(name, crop, ax, ay, r[2] - r[0], r[3] - r[1])


DONE = []


def fade(frames, steps=6):
    """La mort d'un esprit : il monte un peu et s'efface en pointillé, sans tomber."""
    out = []
    for i in range(steps + 1):
        f = frames[i % len(frames)]
        c = Image.new("RGBA", (f.width, f.height + steps))
        c.alpha_composite(f, (0, steps - i))
        px = c.load()
        for y in range(c.height):
            for x in range(c.width):
                if (x * 7 + y * 13 + (x * y) % 5) % steps < i:
                    px[x, y] = (0, 0, 0, 0)
        out.append(c)
    return out, (0, steps)


# nom (celui du dessin de base dans personnages/aventure_heros_et_monstres.txt), dossier du dessin de base, côté où il regarde (1 : à droite),
# puis ce qu'il a en plus. Un dossier : l'animation vient du pack. « hop », « lunge », « flatten », « fade » : fabriquée.
# lift : la hauteur où il vole (RpgArt.Cast.lift), pour qu'il plonge en attaquant et tombe jusqu'au sol en mourant.
G2 = "Gothicvania/Characters/Grotto-escape-2-boss-dragon/sprites/"
SNAKE, FROG, SHROOM, TOAD = WP + "Grotto-escape-2-snake/sprites/", M + "sunny-froggy/Sprites/", M + "sunny-mushroom/sprites/", GC + "mutant-toad/Sprites/"
OGRE, GHOST, LIZ = GC + "Ogre/Sprites/", GC + "Ghost-Files/Sprites/", WP + "Grotto-escape-2-lizzard/sprites/"
BEAST, HOUND, MONSTER = GC + "Hell-Beast-Files/", GC + "Hell-Hound-Files/Sprites/", T + "Monster Pack Files/Sprites/"
FOES = [
    # Prairie.
    ("snake", SNAKE + "walk", 1, dict(idle=SNAKE + "idle", attack=SNAKE + "shoot")),
    ("bird", GC + "flying-bird/Sprites/Colored", 1, dict(lift=30)),
    ("froggy", FROG + "walking", -1, dict(attack=FROG + "taunting")),
    ("shroom", SHROOM + "walking", 1, dict(attack=SHROOM + "breatth-attack")),
    ("lancer", T + "Living Pack 1/Frog/Sprites", -1, dict(walk="hop")),
    ("toad", TOAD + "idle", 1, dict(walk=TOAD + "jump", attack=TOAD + "attack")),
    # Forêt.
    ("wolf", GC + "wolf-runing-cycle/Sprites", 1, {}),
    ("crow", GC + "crow/Sprites/fly", -1, dict(lift=32)),
    ("merman", GC + "meerman/Sprites", -1, dict(walk="hop")),
    ("treant", MONSTER + "Treant", -1, dict(walk="hop")),
    ("ogre", OGRE + "Idle", -1, dict(walk=OGRE + "walk", attack=OGRE + "Attack")),
    # Grotte.
    ("reaper", GC + "death/Sprites/No-lamp-walk", 1, dict(death=("back", GC + "death/Sprites/rise"))),
    ("wisp", GC + "enemy-ghost/Sprites/no-particles", 1, dict(lift=24, death="fade")),
    ("ghost", GHOST + "Idle", -1, dict(walk=GHOST + "Chase", attack=GHOST + "Shriek", death=GHOST + "Vanish")),
    ("lizard", LIZ + "walk", 1, dict(idle=LIZ + "idle", run=LIZ + "run", attack=LIZ + "tongue")),
    ("skull", GC + "Fire-Skull-Files/Sprites/NoFire", -1, dict(lift=6)),
    ("jumper", MONSTER + "Jumping-Demon", -1, dict(walk="hop")),
    # Désert.
    ("bug", WP + "alien-walking-enemy/Sprites/walk", -1, dict(idle=WP + "alien-walking-enemy/Sprites/Idle")),
    ("mummy", T + "Living Pack 1/Mummy/Sprites", -1, dict(walk="hop")),
    ("beast", BEAST + "Idle/Sprites", -1, dict(walk="hop", attack=BEAST + "Breath/Sprites", death=BEAST + "Burn/Sprites")),
    # Glace.
    ("bird_white", GC + "flying-bird/Sprites/white", 1, dict(lift=30)),
    ("ogre_bare", OGRE + "idle-unarmed", -1, dict(walk=OGRE + "walk-unarmed")),
    ("nightmare", GC + "Nightmare-Files/Sprites/Idle", -1, dict(walk=GC + "Nightmare-Files/Sprites/Run")),
    # Volcan.
    ("hound", HOUND + "Walk", -1, dict(idle=HOUND + "Idle", run=HOUND + "Run", attack=HOUND + "Jump")),
    ("imp", GC + "flying-eye-demon/Sprites", -1, dict(lift=28)),
    ("dragon", G2 + "idle", -1, dict(walk="hop", attack=G2 + "breath", attack2=G2 + "tail")),
]


def foe(name, folder, face, more):
    base = frames_of(folder)
    rest = base[0].getbbox()
    lift = more.get("lift", 0)
    out = []

    def pack(kind, rel, back=False):
        fr = frames_of(rel)
        if back:
            fr = fr[::-1]
        # Même toile que le dessin de base : même point des pieds. Sinon, le milieu du bas de sa première image.
        out.append(part("%s_%s" % (name, kind), fr, rest if fr[0].size == base[0].size and not back else None))

    for kind in ("idle", "walk", "run", "attack", "attack2"):
        how = more.get(kind)
        if how == "hop":
            fr, sh = hop(base, 2 if rest[3] - rest[1] > 40 else 3)
            out.append(part(name + "_walk", fr, rest, sh))
        elif how:
            pack(kind, how)
        elif kind == "attack":
            fr, sh = lunge(base, face, dive=lift // 3)
            out.append(part(name + "_attack", fr, rest, sh))
    how = more.get("death")
    if how == "fade":
        fr, sh = fade(base)
        out.append(part(name + "_death", fr, rest, sh))
    elif isinstance(how, tuple):
        pack("death", how[1], back=True)
    elif how:
        pack("death", how)
    else:
        fr = flatten(base[0], max(0, lift))
        out.append(part(name + "_death", fr, (0, 0, fr[0].width, rest[3] - rest[1])))
    return out


def necro():
    """Le nécromancien : une planche en grille, toutes les animations sur la même toile, donc le même point des pieds.
    Le coup à l'étoile et le sort à l'orbe sont ses deux attaques ; le coup sans effet (troisième ligne bis) reste en réserve."""
    im = Image.open(NECRO).convert("RGBA")
    cw, ch = 160, 128
    rows = []
    for y in range(im.height // ch):
        cells = [im.crop((x * cw, y * ch, (x + 1) * cw, (y + 1) * ch)) for x in range(im.width // cw)]
        while cells and cells[-1].getbbox() is None:
            cells.pop()
        # Une case vide au milieu d'une ligne (le clignotement du « touché ») ne se garde pas.
        rows.append([c for c in cells if c.getbbox()])
    rest = rows[0][0].getbbox()
    names = ["necro", "necro_walk", "necro_attack", "necro_attack3", "necro_attack2", "necro_hurt", "necro_death"]
    return [part(n, fr, rest) for n, fr in zip(names, rows)]


def sheets():
    """Une planche de contrôle par monstre : une ligne par animation."""
    names = []
    for name in [f[0] for f in FOES] + ["necro"]:
        rows = []
        for n, crop, ax, ay in DONE:
            if n != name and n.rsplit("_", 1)[0] != name:
                continue
            w, h = crop[0].size
            row = Image.new("RGBA", (len(crop) * (w + 2) + 2, h + 4), (58, 74, 66, 255))
            for i, f in enumerate(crop):
                row.alpha_composite(f, (2 + i * (w + 2), 2))
            rows.append(row)
        out = Image.new("RGBA", (max(r.width for r in rows), sum(r.height + 2 for r in rows)), (30, 36, 34, 255))
        y = 0
        for r in rows:
            out.paste(r, (0, y))
            y += r.height + 2
        z = 4 if out.width < 400 else 2
        out.resize((out.width * z, out.height * z), Image.NEAREST).save(os.path.join(SHOW, name + ".png"))


HEAD = "; Marche, attaque et mort des monstres des mondes : pack Legacy Collection et images fabriquées, par\n" \
       "; tools/rpg/convertir_monstres.py. Format : voir games/pixel/PxPack.kt.\n\n"

if __name__ == "__main__":
    parts = [p for spec in FOES for p in foe(*spec)] + necro()
    text = HEAD + "\n".join(parts)
    with open(os.path.join(OUT, "personnages/monstres_animes.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print("personnages/monstres_animes.txt", len(parts), "dessins,", len(text) // 1024, "Ko")
    if SHOW:
        sheets()
