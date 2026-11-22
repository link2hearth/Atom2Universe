"""Transcrit une nébuleuse peinte (pack « SBS - Seamless Space Backgrounds », Screaming Brain Studios, CC0) en
numéros de couleur pour le fond de Space Fight.

    python -I tools/spacefight/convertir_nebuleuses.py <image 1024x1024> <nom> [décalage x] [aperçu.png voile accent]

Écrit app/src/main/assets/pixel/decors/nebuleuses/<nom>.bin, lu par SfNebula.

L'image n'en garde aucune couleur. Chaque pixel devient un octet : sa matière × 16 + un niveau de 0 (noir) à 15.
- matière 0, le voile : la teinte dominante de l'image ;
- matière 1, l'accent : la seconde teinte (filaments, volutes) quand l'image en a une ;
- matière 2, les étoiles : les points nettement plus clairs que leur entourage.
Le jeu choisit ensuite un dégradé de la palette par matière et trame les niveaux : la même image se recolore à
volonté, et le fond reste aussi sombre qu'on le veut pour que les balles restent lisibles.

On découpe une tranche de 360 px de large (la largeur de l'écran du jeu) sur toute la hauteur : l'image se raccorde
en haut et en bas, le défilement boucle donc sans couture. [décalage x] choisit la tranche (l'image se raccorde aussi
sur les côtés, tout décalage convient).

L'aperçu facultatif rend la tranche comme le jeu le ferait, avec les dégradés voile et accent donnés en lettres de
PxPal (par exemple 01lm 01tu), à l'échelle 2.
"""
import os
import sys
import zlib

import numpy as np
from PIL import Image

W = 360
PAL = [0x0b0b14, 0x1c1c2e, 0x2e3350, 0x4a5578, 0x7b89a8, 0xb8c4d8, 0xf4f4f4,
       0x5a1f2e, 0xb0303a, 0xe8553a, 0xf59a34, 0xffd75e, 0xfff3b0,
       0x1f4d3a, 0x2f8f4e, 0x7bd65a, 0xc8f58a,
       0x173a6b, 0x2867c4, 0x4aa8ff, 0x9be0ff,
       0x3b1f5e, 0x7a3fb8, 0xc066e8, 0xff9ee0,
       0x4a2f1e, 0x8a5a34, 0xc89058, 0xe8c898,
       0x0f5e63, 0x1fa8a0, 0x6ff0d8]
KEYS = "0123456789abcdefghijklmnopqrstuv"
BAYER = [0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5]
STAR_RAMP = "2345"
STAR_CONTRAST = .16


def blur(a, r):
    """Moyenne sur un carré de côté 2r+1, l'image étant raccordée sur ses bords (pas de couture)."""
    for axis in (0, 1):
        p = np.concatenate([np.take(a, range(-r, 0), axis=axis), a, np.take(a, range(0, r + 1), axis=axis)], axis=axis)
        c = np.cumsum(p, axis=axis)
        n = a.shape[axis]
        a = (np.take(c, range(2 * r + 1, 2 * r + 1 + n), axis=axis) - np.take(c, range(1, n + 1), axis=axis)) / (2 * r + 1)
    return a


def hue(rgb):
    r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]
    mx = rgb.max(-1); mn = rgb.min(-1); d = np.maximum(mx - mn, 1e-6)
    h = np.where(mx == r, ((g - b) / d) % 6, np.where(mx == g, (b - r) / d + 2, (r - g) / d + 4)) / 6
    return h % 1, (mx - mn) / np.maximum(mx, 1e-6)


def circ(a, b):
    d = np.abs(a - b) % 1
    return np.minimum(d, 1 - d)


def two_hues(h, weight):
    """Les deux teintes principales (moyennes circulaires d'un k-moyennes à deux groupes), la plus présente d'abord."""
    h = h.ravel(); weight = weight.ravel()
    hist = np.bincount((h * 36).astype(int) % 36, weights=weight, minlength=36)
    hist = hist + np.roll(hist, 1) * .5 + np.roll(hist, -1) * .5
    c1 = (np.argmax(hist) + .5) / 36
    far = hist * circ((np.arange(36) + .5) / 36, c1) ** 2
    c2 = (np.argmax(far) + .5) / 36
    for _ in range(12):
        near1 = circ(h, c1) <= circ(h, c2)
        out = []
        for m in (near1, ~near1):
            ww = weight * m
            if ww.sum() == 0:
                out.append(None); continue
            ang = h * 2 * np.pi
            out.append((np.arctan2((np.sin(ang) * ww).sum(), (np.cos(ang) * ww).sum()) / (2 * np.pi)) % 1)
        if out[0] is None or out[1] is None:
            break
        c1, c2 = out
    near1 = circ(h, c1) <= circ(h, c2)
    if (weight * near1).sum() < (weight * ~near1).sum():
        c1, c2 = c2, c1
    return c1, c2


def convert(src, x0):
    rgb = np.asarray(Image.open(src).convert("RGB"), dtype=np.float32) / 255
    v = rgb.max(-1)
    soft = np.stack([blur(rgb[..., k], 4) for k in range(3)], -1)
    h, s = hue(soft)
    vs = soft.max(-1)
    # Les étoiles : un point bien plus clair que ce qui l'entoure.
    # Le grain de la peinture ne doit pas en devenir : seuls les points francs passent.
    contrast = v - blur(v, 3)
    star = (contrast > STAR_CONTRAST) & (v > np.percentile(v, 99.3))
    sky = v[~star]
    lo, hi = np.percentile(sky, 6), np.percentile(sky, 99.6)
    level = np.clip((v - lo) / max(hi - lo, 1e-3), 0, 1)
    level = np.rint(level * 15).astype(np.uint8)
    # Le voile et l'accent : la teinte du flou (une teinte pixel par pixel serait du bruit dans le sombre).
    weight = s * vs * (vs > np.percentile(vs, 50))
    c1, c2 = two_hues(h, weight)
    if circ(np.array(c1), c2) > .05:
        near2 = circ(h, c2) < circ(h, c1)
        # L'accent est la teinte la plus lumineuse des deux : les filaments, les volutes claires.
        if vs[near2].mean() < vs[~near2].mean():
            near2, c1, c2 = ~near2, c2, c1
        accent = near2
    else:
        accent = np.zeros_like(v, bool)
    mat = np.where(star, 2, np.where(accent, 1, 0)).astype(np.uint8)
    slevel = np.clip(np.rint(4 + (contrast - STAR_CONTRAST) / .4 * 11), 4, 15).astype(np.uint8)
    out = mat * 16 + np.where(star, slevel, level)
    cols = (np.arange(W) + x0) % out.shape[1]
    return out[:, cols], (c1, c2)


def preview(data, ramps, path):
    hh, ww = data.shape
    img = np.zeros((hh, ww, 3), np.uint8)
    ys, xs = np.mgrid[0:hh, 0:ww]
    thr = (np.array(BAYER)[(ys & 3) * 4 + (xs & 3)] + .5) / 16
    mat = data >> 4; lev = (data & 15) / 15
    for m, ramp in enumerate(ramps):
        f = lev * (len(ramp) - 1); i = np.floor(f).astype(int)
        k = np.minimum(i + (f - i > thr), len(ramp) - 1)
        for j, ch in enumerate(ramp):
            c = PAL[KEYS.index(ch)]
            img[(mat == m) & (k == j)] = (c >> 16, (c >> 8) & 255, c & 255)
    Image.fromarray(img).resize((ww * 2, hh * 2), Image.NEAREST).save(path)


def main():
    src, name = sys.argv[1], sys.argv[2]
    x0 = int(sys.argv[3]) if len(sys.argv) > 3 else 0
    data, hues = convert(src, x0)
    root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    # Un nom finissant par .bin est un chemin : pour essayer sans toucher aux données du jeu.
    dest = name if name.endswith(".bin") else os.path.join(root, "app", "src", "main", "assets", "pixel", "decors", "nebuleuses", name + ".bin")
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    raw = bytes([data.shape[1] >> 8, data.shape[1] & 255, data.shape[0] >> 8, data.shape[0] & 255]) + data.tobytes()
    with open(dest, "wb") as f:
        f.write(zlib.compress(raw, 9))
    share = np.bincount((data >> 4).ravel(), minlength=3) / data.size
    print(f"{name}: {data.shape[1]}x{data.shape[0]}, {os.path.getsize(dest) // 1024} Ko, teintes {hues[0]:.2f}/{hues[1]:.2f}, "
          f"voile {share[0]:.0%} accent {share[1]:.0%} étoiles {share[2]:.2%}")
    if len(sys.argv) > 6:
        preview(data, [sys.argv[5], sys.argv[6], STAR_RAMP], sys.argv[4])


if __name__ == "__main__":
    main()
