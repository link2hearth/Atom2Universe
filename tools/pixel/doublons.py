"""Cherche dans la bibliothèque pixel les dessins qui ont la même forme et ne diffèrent que par leurs couleurs.

    python -I tools/pixel/doublons.py

Un seul suffit alors : les autres couleurs se font dans le jeu, en repeignant la palette (PxPack.anim avec une
repeinte, PxColor.hsv, PxColor.only). Les fichiers de zones (qui décrivent un autre dessin) ne comptent pas.
"""
import hashlib
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pxpack  # noqa: E402

if __name__ == "__main__":
    groups = {}
    for d, subs, files in os.walk(pxpack.LIBRARY):
        subs.sort()
        for f in sorted(files):
            path = os.path.join(d, f)
            if not f.endswith(".txt") or "_zones" in f or "\n~" not in open(path, encoding="utf-8").read():
                continue
            rel = os.path.relpath(path, pxpack.LIBRARY).replace("\\", "/")[:-4]
            for name, frames in pxpack.read(path):
                h = hashlib.md5()
                h.update(("%d %d %d" % (len(frames), frames[0].width, frames[0].height)).encode())
                for fr in frames:
                    h.update(fr.getchannel("A").tobytes())
                groups.setdefault(h.hexdigest(), []).append("%s : %s" % (rel, name))
    n = 0
    for same in groups.values():
        if len(same) > 1:
            n += 1
            print("Même forme, %d dessins :" % len(same))
            for s in same:
                print("    " + s)
    print("%d série(s) de même forme" % n)
