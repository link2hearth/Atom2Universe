"""Fabrique les planches d'aperçu de toute la bibliothèque pixel : une image par fichier, chaque dessin sous son nom.

    python -I tools/pixel/planches.py "<dossier où poser les planches>" [dossier de la bibliothèque à refaire, ex. effets]

Lit app/src/main/assets/pixel/**/*.txt (format de games/pixel/PxPack.kt) et écrit <dossier>/<sous-dossier>/<fichier>.png,
plus <dossier>/CATALOGUE.txt : la liste de tous les fichiers et de leurs dessins. Les planches écrites à la main au
format de PxSheet (lettres de la palette commune) sont listées dans le catalogue, sans image.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pxpack  # noqa: E402

OUT = sys.argv[1]
ONLY = sys.argv[2] if len(sys.argv) > 2 else None

if __name__ == "__main__":
    catalogue = ["La bibliothèque pixel : app/src/main/assets/pixel/", "Dans le code : PxLibrary.pack(assets, \"<dossier>/<fichier>\").anim(\"<dessin>\")", ""]
    for d, subs, files in os.walk(pxpack.LIBRARY):
        subs.sort()
        for f in sorted(files):
            if not f.endswith(".txt"):
                continue
            path = os.path.join(d, f)
            rel = os.path.relpath(path, pxpack.LIBRARY).replace("\\", "/")[:-4]
            text = open(path, encoding="utf-8").read()
            if "\n~" not in text:
                names = [line.split()[0][1:] for line in text.split("\n") if line.startswith("@")]
                catalogue += ["%s.txt   (dessiné à la main, format PxSheet, %d dessins)" % (rel, len(names)), "    " + ", ".join(names), ""]
                continue
            drawings = pxpack.read(path)
            catalogue += ["%s.txt   (%d dessins, %d Ko)" % (rel, len(drawings), len(text) // 1024),
                          "    " + ", ".join("%s (%d)" % (n, len(fr)) if len(fr) > 1 else n for n, fr in drawings), ""]
            if ONLY and not rel.startswith(ONLY):
                continue
            pages = pxpack.sheet("pixel/%s.txt" % rel, drawings, os.path.join(OUT, rel))
            print("%s : %d dessins, %d planche(s)" % (rel, len(drawings), pages))
    if not ONLY:
        with open(os.path.join(OUT, "CATALOGUE.txt"), "w", encoding="utf-8", newline="\r\n") as f:
            f.write("\n".join(catalogue))
