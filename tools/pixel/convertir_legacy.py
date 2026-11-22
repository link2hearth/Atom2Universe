"""Range tout le pack « Legacy Collection » (ansimuz, domaine public CC0) dans la bibliothèque pixel commune.

    python -I tools/pixel/convertir_legacy.py "<dossier Assets du pack Legacy>"

Écrit, sous app/src/main/assets/pixel/ et au format de games/pixel/PxPack.kt :

- effets/legacy.txt                      les explosions, coups et tirs (ancrage : le centre)
- personnages/legacy_<thème>.txt         tous les personnages, une animation par dessin (ancrage : les pieds)
- decors/legacy_<thème>_<n>.txt          les couches des décors et leurs tuiles, entières (ancrage : le coin haut gauche)
- objets/legacy.txt                      armes, gemmes, astéroïdes, portraits… (ancrage : le centre)

Thèmes : gothique (Gothicvania), scifi (Warped), rpg (TinyRPG), mignons (Misc).
Le nom d'un dessin vient de son dossier : « Hell-Hound-Files/Sprites/Run » donne « hell_hound_run ».
Les planches assemblées (spritesheet, atlas) et les aperçus du pack sont laissés de côté : on prend les images une à une.
Les dessins retouchés pour l'Aventure (personnages/aventure_heros_et_monstres.txt…) restent faits par tools/rpg.
"""
import os
import re
import sys
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pxpack  # noqa: E402

ROOT = sys.argv[1]
THEMES = {"Gothicvania": "gothique", "Warped": "scifi", "TinyRPG": "rpg", "Misc": "mignons"}
# Des dossiers et des fichiers qui ne sont pas des dessins à prendre : planches assemblées, aperçus, doublons.
SKIP_DIR = re.compile(r"spritesheet|spritsheet|preview|mockup|psd|gif|old version|portraits with bg", re.I)
SKIP_FILE = re.compile(r"spritesheet|spritsheet|sheet\.png|atlas|preview|sprites\.png| copy|x2\.png|x3\.png|-big\.png|^explosion-5\.png$|aseprite", re.I)
# Des mots du chemin qui ne disent rien du dessin.
NOISE = {"sprites", "sprite", "png", "layers", "layer", "layered", "files", "file", "characters", "environments", "web", "pack", "frames"}
# Au-delà, un fichier de décors est coupé en plusieurs (un jeu ne lit que ceux dont il se sert).
DECOR_MAX = 1000 * 1024


def slug(*parts):
    words = []
    for p in parts:
        for w in re.split(r"[^A-Za-z0-9]+", p):
            w = w.lower()
            if w and w not in NOISE and (not words or words[-1] != w):
                words.append(w)
    return "_".join(words)


def stem(name):
    return re.sub(r"\d+", "", os.path.splitext(name)[0]).lower()


def padded(frames):
    """Des images de tailles différentes ramenées à la plus grande, alignées par le milieu du bas."""
    w, h = max(f.width for f in frames), max(f.height for f in frames)
    out = []
    for f in frames:
        im = Image.new("RGBA", (w, h))
        im.paste(f, ((w - f.width) // 2, h - f.height))
        out.append(im)
    return out


def cropped(frames):
    bb = [f.getbbox() for f in frames if f.getbbox()]
    if not bb:
        return None, None
    box = (min(b[0] for b in bb), min(b[1] for b in bb), max(b[2] for b in bb), max(b[3] for b in bb))
    return [f.crop(box) for f in frames], box


def collect():
    """Tous les dessins : (genre, thème, nom, images, ancrage)."""
    out = []
    for d, subs, files in os.walk(ROOT):
        subs[:] = sorted(s for s in subs if not SKIP_DIR.search(s))
        rel = os.path.relpath(d, ROOT).replace("\\", "/")
        if SKIP_DIR.search(rel):
            continue
        pngs = sorted((f for f in files if f.lower().endswith(".png") and not f.startswith(".") and not SKIP_FILE.search(f)), key=pxpack.nat)
        if not pngs:
            continue
        seg = rel.split("/")
        if seg[0] == "Explosions and Magic":
            kind, theme, path = "effets", "", seg[1:]
        elif len(seg) > 1 and seg[1] == "Characters":
            kind, theme, path = "personnages", THEMES[seg[0]], seg[2:]
        elif len(seg) > 1 and seg[1] == "Environments":
            kind, theme, path = "decors", THEMES[seg[0]], seg[2:]
        else:
            kind, theme, path = "objets", "", seg[1:] if seg[0] != "Misc" else seg[1:]
        images = [Image.open(os.path.join(d, f)).convert("RGBA") for f in pngs]
        # Une animation : plusieurs images du même nom (au numéro près), hors décors.
        same = len({stem(f) for f in pngs}) == 1 or (len({i.size for i in images}) == 1 and all(re.search(r"\d", f) for f in pngs))
        if kind != "decors" and len(pngs) > 1 and same:
            groups = [(slug(*path), images)]
        else:
            groups = [(slug(*path, os.path.splitext(f)[0]), [im]) for f, im in zip(pngs, images)]
        for name, frames in groups:
            if kind == "decors":
                if not frames[0].getbbox():
                    continue
                out.append((kind, theme, name, frames, (0, 0)))
                continue
            frames, box = cropped(padded(frames))
            if frames is None:
                continue
            w, h = frames[0].size
            out.append((kind, theme, name, frames, (w // 2, h) if kind == "personnages" else (w // 2, h // 2)))
    return out


if __name__ == "__main__":
    files = {}
    seen = set()
    for kind, theme, name, frames, anchor in collect():
        base, n = name, 2
        while (kind, name) in seen:
            name, n = "%s_%d" % (base, n), n + 1
        seen.add((kind, name))
        key = "%s/legacy%s" % (kind, "_" + theme if theme else "")
        files.setdefault(key, []).append((name, pxpack.encode(name, frames, *anchor), len(frames)))
    what = {"effets": "Les explosions, coups et tirs", "personnages": "Les personnages", "decors": "Les décors (couches et tuiles)", "objets": "Les objets"}
    total = 0
    for key in sorted(files):
        items = files[key]
        # Les décors, lourds, sont coupés en fichiers numérotés.
        chunks, cur, size = [], [], 0
        for it in items:
            if key.startswith("decors") and cur and size + len(it[1]) > DECOR_MAX:
                chunks.append(cur)
                cur, size = [], 0
            cur.append(it)
            size += len(it[1])
        chunks.append(cur)
        for n, chunk in enumerate(chunks):
            rel = key if len(chunks) == 1 else "%s_%d" % (key, n + 1)
            ko = pxpack.write(rel, ["%s du pack « Legacy Collection » (ansimuz, domaine public CC0), rangés par tools/pixel/convertir_legacy.py." % what[key.split("/")[0]],
                                    "Format : voir games/pixel/PxPack.kt. Ne pas retoucher à la main."], [it[1] for it in chunk])
            total += len(chunk)
            print("%s.txt : %d dessins, %d images, %d Ko" % (rel, len(chunk), sum(it[2] for it in chunk), ko))
    print("%d dessins en tout" % total)
