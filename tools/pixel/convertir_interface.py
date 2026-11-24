"""Les icônes de l'interface de la bande de l'Aventure (24/11/2026) : boutons, crâne du boss, ressources, prises dans
les packs du giga pack (Documents NON commit du projet/Giga pixel pack), à la place des icônes dessinées à la main.

    python -I tools/pixel/convertir_interface.py

Écrit objets/interface_bande.txt (format de games/pixel/PxPack.kt), un dessin par icône, rognée au plus près :
    ui_bag, ui_map, ui_mug, ui_chest   les quatre boutons (sac, carte des mondes, taverne, boutique) ;
    ui_skull                           le boss au bout des vagues ;
    ui_coin, ui_ore, ui_dust, ui_food  l'or, le minerai, la poussière, les vivres.
La bande les pose sur sa couche de l'interface, à la finesse de l'écran (RpgScene.hud, RpgBandView).
"""
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pxpack  # noqa: E402

GIGA = os.path.normpath(os.path.join(pxpack.LIBRARY, "..", "..", "..", "..", "..", "..", "Documents NON commit du projet", "Giga pixel pack"))


def pack(prefix):
    (d,) = [x for x in os.listdir(GIGA) if x.startswith(prefix + " ")]
    return os.path.join(GIGA, d)


def strip(prefix, name, frames=1):
    """La première image d'une bande de [frames] images côte à côte."""
    im = Image.open(os.path.join(pack(prefix), name)).convert("RGBA")
    return im.crop((0, 0, im.width // frames, im.height))


def cell(prefix, name, size, col, row):
    """La case ([col], [row]) d'une planche en grille de [size] pixels."""
    im = Image.open(os.path.join(pack(prefix), name)).convert("RGBA")
    return im.crop((col * size, row * size, (col + 1) * size, (row + 1) * size))


ICONS = [
    ("ui_bag", lambda: strip("164", "spr_sack_closed.png")),
    ("ui_map", lambda: strip("164", "spr_map.png")),
    ("ui_mug", lambda: strip("052", "spr_beer_1.png")),
    ("ui_chest", lambda: strip("033", "spr_Chest_6_closed.png")),
    ("ui_skull", lambda: strip("148", "Skull_Coin_strip8.png", 8)),
    ("ui_coin", lambda: strip("053", "spr_cozy_coin_strip7.png", 7)),
    # Comme les icônes du minerai et de la poussière ailleurs dans le jeu : une pierre de lave, une étoile turquoise.
    ("ui_ore", lambda: cell("082", "Sheet_1_Small_Fantasy_Crystals.png", 64, 7, 0)),
    ("ui_dust", lambda: cell("082", "Sheet_1_Small_Fantasy_Crystals.png", 64, 5, 3)),
    ("ui_food", lambda: cell("150", "Sheet_2_Food_And_Cooking.png", 32, 1, 4)),
]


def main():
    parts = []
    for name, get in ICONS:
        im = get()
        # Les pixels à demi transparents du pack tombent : pleins au-delà de la moitié, vides en deçà.
        im.putdata([p if p[3] >= 128 else (0, 0, 0, 0) for p in im.get_flattened_data()])
        im = im.crop(im.getbbox())
        parts.append(pxpack.encode(name, [im], im.width // 2, im.height - 1, limit=pxpack.MAX_COLORS))
        print(name, im.size)
    kb = pxpack.write("objets/interface_bande", [
        "Les icônes de l'interface de la bande de l'Aventure (tools/pixel/convertir_interface.py).",
        "Packs du giga pack : 164 Treasure & Storage (sac, carte), 150 RPG Consumables (vivres), 052 Cozy Interior Village Tavern (chope),",
        "033 Cozy Chests & Mimics (coffre), 148 Rotating Treasure Coins (crâne), 053 Cozy Loot & Currency (or),",
        "082 Fantasy Minerals & Crystals (minerai, poussière)."], parts)
    print("objets/interface_bande.txt", kb, "Ko")


if __name__ == "__main__":
    main()
