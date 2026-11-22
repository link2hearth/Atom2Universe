"""Les ennemis du pack GandalfHardcore pour l'Aventure : leurs animations (repos, marche, un ou deux coups, touché,
mort), leurs couleurs (celles du pack ; le slime se complète de rampes PxRamps) ; plus les boss repris de l'ancienne
version (pack Legacy, déjà dans la bibliothèque du jeu).

Pour le jeu (les six mondes de GAME, dans l'ordre de RpgArt.GH_FOES) :
    python -I tools/pixel/convertir_gandalf_ennemis.py --jeu "<pack GandalfHardcore>"
Des aperçus (une planche par biome et un GIF par ennemi) :
    python -I tools/pixel/convertir_gandalf_ennemis.py "<pack GandalfHardcore>" "<dossier des aperçus>" [clé…]

Ce que le pack n'a pas est inventé à partir de ses images, et marqué « inventée » sur les aperçus :
- la marche d'un ennemi qui vole est son vol ; celle d'un ennemi posé, un petit saut ou un balancement ;
- l'attaque, un élan vers le héros (recul, bond en avant, retour) ;
- la mort, un éclair blanc puis le dessin qui s'éparpille en cendres, comme les morts du pack.
Les ennemis trop grands pour la bande (plus de 76 pixels) vont sur la couche deux fois plus fine (« fine = 2 »).
"""
import colorsys
import math
import os
import random
import re
import struct
import sys
import time
import warnings

from PIL import Image, ImageDraw, ImageFont

warnings.filterwarnings("ignore", category=DeprecationWarning)
HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)
import pxpack  # noqa: E402

PAD = 12  # marge autour de chaque case : de la place pour l'élan et les cendres
BAND = 76  # hauteur de la bande de combat, en pixels du jeu

# ---- la table des ennemis ---------------------------------------------------------------------------------------
EN = "GandalfHardcore Pixel Art Enemies/"
HE = "GandalfHardcore Hell Asset Pack 32x32/GandalfHardcore The Damned Enemies and NPCs/"
DE = "GandalfHardcore Desert Asset Pack 32x32/GandalfHardcore Enemies/"
SU = "GandalfHardcore Succubus/"
ZO = "GandalfHardcore Zombies/"
# Les boss repris de l'ancienne version (pack Legacy Collection) : leurs dessins sont déjà dans la bibliothèque.
LEGACY = r"C:\Users\link2\Downloads\Pixels\basic asset pack\Legacy Collection\Legacy Collection\Assets"


def R(row, a=None, b=None):
    """Une rangée de la planche (cases vides retirées), ou une partie de rangée."""
    return ("r", row, a, b)


def RR(*rows):
    return ("rr", rows)


def T(tag):
    """Une étiquette du fichier Aseprite."""
    return ("t", tag)


def FL(a, b):
    """Les images a à b-1 de la planche lue de gauche à droite (cases vides gardées)."""
    return ("f", a, b)


def PX(file, name):
    """Un dessin déjà dans la bibliothèque du jeu (assets/pixel/personnages/<file>.txt) : les boss de l'ancienne version."""
    return ("px", file, name)


SAME = ("same", "idle")  # la marche d'un ennemi qui vole : son vol


def INV(kind, src="idle"):
    """Une animation inventée (lunge, hop, bob, dissolve) à partir d'une autre animation ou d'une spec."""
    return ("inv", kind, src)


class Foe:
    def __init__(self, key, name, files, anims, mode="rows", fine=1, cols=None, ase=None, flip=False, human=False,
                 layers=(), outfits=()):
        self.key, self.name, self.files, self.anims = key, name, files, anims
        self.mode, self.fine, self.cols, self.ase, self.flip, self.human = mode, fine, cols, ase, flip, human
        self.layers, self.outfits = layers, outfits  # mode « pieces » : calques de gandalf_heros et leurs habillages


def colors(folder, pattern, names):
    return [(n, folder + pattern % n) for n in names]


FOES = [
    # -- Prairie
    Foe("slime", "Slime", colors("GandalfHardcore Slime Enemy/", "Slime %s.png", ["blue", "green", "red"]),
        dict(idle=R(0), walk=R(1), attack=INV("lunge", "walk"), death=R(2))),
    Foe("rat", "Rat", [("", EN + "Rat sheet.png")], dict(idle=R(0), walk=R(1), attack=R(2), death=R(3)), flip=True),
    Foe("mushroom", "Champignon", [("", EN + "Mushroom sheet.png")], dict(idle=R(0), walk=R(1), attack=R(2), death=R(3))),
    Foe("plant", "Plante", [("", EN + "Plant sheet.png")], dict(idle=R(0), walk=R(1), attack=R(2), death=R(3))),
    Foe("goblin", "Gobelin", colors("GandalfHardcore Goblin sheet/", "Goblin enemy %s sheet.png",
                                    ["green", "red", "brown", "lime", "bright green", "dark green"]),
        dict(idle=T("Idle"), walk=T("Run"), attack=T("Attack"), death=T("Death")),
        mode="flat", ase="GandalfHardcore Goblin sheet/Goblin enemy.ase"),
    Foe("brigand", "Brigand", [], dict(idle=("idle", None), walk=("run", None), attack=("slash", None), hurt=("hurt", (0, 3)), death=("hurt", (3, 10))), mode="pieces", human=True,
        layers=[("m_skin", None), ("m_boots", "boots"), ("m_pants", "pants"), ("m_shirt", "shirt"), ("m_gloves", "boots"),
                ("m_hair", "hair"), ("m_helm_b", "scarf"), ("m_sword", "metal")],
        outfits=[("", {}), ("", dict(shirt="TAN", pants="GREEN", scarf="RED", boots="AMBER", hair="INK")),
                 ("", dict(shirt="SLATE", pants="NAVY", scarf="AMBER", boots="TAN", hair="AMBER")),
                 ("", dict(shirt="GREEN", pants="TAN", scarf="VIOLET", boots="INK", hair="RED")),
                 ("", dict(shirt="RED", pants="INK", scarf="SILVER", boots="AMBER", hair="TAN")),
                 ("", dict(shirt="AMBER", pants="SLATE", scarf="JADE", boots="RED", hair="SILVER"))]),
    Foe("orc", "Orc", [("", EN + "Orc sheet.png")], dict(idle=R(0), walk=R(1), attack=R(2), death=R(3))),
    # La citrouille regarde à droite dans le pack ; elle n'a pas de marche (petits sauts). Rangée 2 : sa graine crachée.
    Foe("pumpkin", "Citrouille", [("", EN + "Pumpkin.png")], dict(idle=R(0), walk=INV("hop"), attack=R(1), death=R(3)), flip=True),
    # Le mimic du pack, simple ennemi (le coffre-mimic qui défile au bas de la bande reste le sien).
    Foe("mimic", "Mimic", [("", EN + "Mimic sheet.png")], dict(idle=R(0), walk=R(1), attack=R(2), death=R(3))),
    # -- Forêt sombre
    Foe("bat", "Chauve-souris", [("", EN + "Bat sheet.png")], dict(idle=R(0), walk=SAME, attack=R(1), death=R(2))),
    Foe("mosquito", "Moustique", [("", EN + "Mosquito sheet.png")], dict(idle=R(0), walk=SAME, attack=INV("lunge"), death=R(1))),
    Foe("eye", "Œil volant", [("", EN + "Flying Eye sheet.png")], dict(idle=R(0), walk=SAME, attack=INV("lunge"), death=R(1))),
    Foe("tree", "Arbre damné", [("", HE + "Tree Damned.png")],
        dict(idle=R(0, 0, 1), walk=INV("bob"), attack=INV("lunge"), death=R(0))),
    Foe("flies", "Mouches", [("", HE + "Plague Flies.png")], dict(idle=R(0), walk=SAME, attack=INV("lunge"), death=R(1))),
    Foe("lamia", "Lamia", [("", EN + "Lamia sheet.png"), ("dénudée", EN + "Bare Lamia sheet.png")],
        dict(idle=R(0), walk=R(1), attack=R(2), death=R(3))),
    Foe("spider", "Araignée géante", [("", "GandalfHardcore Pixel Art Spider/GandalfHardcore Pixel Art Spider.png")],
        dict(idle=R(0), walk=R(1), attack=R(3), hurt=R(4), death=R(5)), flip=True),
    Foe("plague", "Médecin de peste", [], dict(idle=("idle", None), walk=("run", None), attack=("slash", None), hurt=("hurt", (0, 3)), death=("hurt", (3, 10))), mode="pieces", human=True,
        layers=[("cape", "cape"), ("m_skin", None), ("m_boots", "boots"), ("m_pants", "pants"), ("m_shirt", "coat"),
                ("m_gloves", "boots"), ("m_hair", "hair"), ("m_helm_p", "mask"), ("m_sword", "metal")],
        outfits=[("", dict(cape="INK", coat="INK", pants="SLATE", boots="TAN", mask="TAN", hair="INK")),
                 ("", dict(cape="RED", coat="INK", pants="INK", boots="AMBER", mask="SILVER", hair="SILVER")),
                 ("", dict(cape="VIOLET", coat="SLATE", pants="INK", boots="INK", mask="AMBER", hair="INK")),
                 ("", dict(cape="GREEN", coat="INK", pants="TAN", boots="TAN", mask="STEEL", hair="AMBER")),
                 ("", dict(cape="NAVY", coat="STEEL", pants="INK", boots="SLATE", mask="COPPER", hair="RED")),
                 ("", dict(cape="AMBER", coat="RED", pants="INK", boots="INK", mask="SILVER", hair="TAN"))]),
    # -- Crypte
    Foe("skeleton", "Squelette", [("os", "GandalfHardcore Skeleton Enemy Sheet/skeleton sheet.png")] +
        colors("GandalfHardcore Skeleton Enemy Sheet/", "skeleton %s.png", ["ghost", "gold", "red", "full white", "retro colors"]),
        # pas d'étiquettes : rangées lues à l'œil (marches 0-23, repos 25-39, attaque 40-46, mort 47-57, retour 58-64)
        dict(idle=FL(25, 30), walk=FL(0, 8), attack=FL(40, 47), death=FL(47, 58)), mode="flat"),
    Foe("zombie", "Zombie", colors("GandalfHardcore Zombies/", "GandalfHardcore Zombie %s sheet.png", ["v1", "v2", "v3", "v4"]),
        dict(idle=T("Idle"), walk=T("Walk"), attack=T("Attack"), hurt=T("Taking Damage"), death=T("Death")),
        mode="flat", ase="GandalfHardcore Zombies/GandalfHardcore Zombie.ase"),
    # Les quatre zombies du pack (n° 18 à 21), chacun à part : ils alternent d'un combat à l'autre.
    *[Foe("zombie%d" % v, "Zombie %d" % v, [("", ZO + "GandalfHardcore Zombie v%d sheet.png" % v)],
          dict(idle=T("Idle"), walk=T("Walk"), attack=T("Attack"), hurt=T("Taking Damage"), death=T("Death")),
          mode="flat", ase=ZO + "GandalfHardcore Zombie.ase") for v in (1, 2, 3, 4)],
    Foe("candle", "Crâne à bougie", [("", HE + "Skull with candle.png")], dict(idle=R(0), walk=INV("hop"), attack=INV("lunge"), death=R(1))),
    Foe("bloated", "Damné gonflé", [("", HE + "Bloated Damned.png")], dict(idle=R(0), walk=R(1), attack=INV("lunge"), death=R(2))),
    Foe("damned", "Damné", [("", HE + "Male Damned.png"), ("couvert", HE + "Male Damned covered.png")],
        dict(idle=R(0), walk=R(1), attack=R(2), death=R(3))),
    Foe("damnee", "Damnée", [("", HE + "Female Damned.png"), ("couverte", HE + "Female Damned covered.png")],
        dict(idle=R(0), walk=R(1), attack=R(2), death=R(3))),
    Foe("bigskull", "Grand crâne", [("", HE + "Large Skull.png")], dict(idle=R(0), walk=SAME, attack=RR(1, 2), death=R(3)), fine=2),
    Foe("vampire", "Dame vampire", [("", "GandalfHardcore Vampire Lady v2/GandalfHardcore Vampire Lady v2.png")],
        dict(idle=R(0, 0, 5), walk=R(0, 5, 13), attack=INV("lunge"), death=INV("dissolve")), human=True),
    # -- Désert
    Foe("scarab", "Scarabée", [("", DE + "Scarab beetle.png")], dict(idle=R(0), walk=R(1), attack=INV("lunge", R(2)), death=R(3)), flip=True),
    Foe("mummy", "Momie", [("", DE + "Mummy.png")], dict(idle=R(0), walk=R(1), attack=R(2), death=R(3))),
    Foe("burnskull", "Crâne en feu", [("", HE + "Burning Skull.png"), ("bleu", HE + "Burning Skull blue.png")],
        dict(idle=R(0), walk=SAME, attack=INV("lunge"), death=R(1))),
    Foe("mine", "Mine démoniaque", [("", HE + "Demon Mine.png")], dict(idle=R(0), walk=SAME, attack=INV("lunge"), death=R(1))),
    Foe("head", "Tête volante", [("", HE + "Flying Demon Head.png")], dict(idle=R(0), walk=SAME, attack=INV("lunge"), death=R(1))),
    Foe("eisheth", "Danseuse (Eisheth)", [("", "GandalfHardcore Bonus Succubus Eisheth/GandalfHardcore Eisheth Bonus.png")],
        dict(idle=R(0), walk=R(1), attack=INV("lunge", R(2)), death=INV("dissolve")), human=True),
    # La succube ailée (n° 55 des animations) : debout, fouet en main, et la même en vol ; elles alternent d'un combat à
    # l'autre. En vol, ses pieds se posent d'après son repos debout (« stand ») : elle flotte au-dessus du chemin.
    Foe("succubus", "Succube ailée", [("", SU + "GandalfHardcore Succubus.png"), ("violette", SU + "GandalfHardcore Succubus purple.png"),
                                      ("rouge", SU + "GandalfHardcore Succubus red.png")],
        dict(idle=T("Whip idle"), walk=T("Walk with whip"), attack=T("Whip attack"), attack2=T("Heavy kick"), hurt=T("Hit"),
             death=T("Death")),
        mode="tagrows", cols=8, ase=SU + "GandalfHardcore Succubus.ase"),
    Foe("succubus_fly", "Succube ailée (en vol)", [("", SU + "GandalfHardcore Succubus.png"),
                                                   ("violette", SU + "GandalfHardcore Succubus purple.png"),
                                                   ("rouge", SU + "GandalfHardcore Succubus red.png")],
        dict(stand=T("Idle"), idle=T("Flying"), walk=T("Fly with whip"), attack=T("Fly attack"), hurt=T("Hit"), death=T("Death")),
        mode="tagrows", cols=8, ase=SU + "GandalfHardcore Succubus.ase"),
    # La succube pâle (n° 51) : la même planche, d'une autre peau ; au sol et en vol, en alternance.
    Foe("pale", "Succube pâle", [("", "GandalfHardcore Pale Succubus/GandalfHardcore Succubus.png")],
        dict(idle=T("Whip idle"), walk=T("Walk with whip"), attack=T("Whip attack"), attack2=T("Heavy kick"), hurt=T("Hit"),
             death=T("Death")),
        mode="tagrows", cols=8, ase=SU + "GandalfHardcore Succubus.ase"),
    Foe("pale_fly", "Succube pâle (en vol)", [("", "GandalfHardcore Pale Succubus/GandalfHardcore Succubus.png")],
        dict(stand=T("Idle"), idle=T("Flying"), walk=T("Fly with whip"), attack=T("Fly attack"), hurt=T("Hit"), death=T("Death")),
        mode="tagrows", cols=8, ase=SU + "GandalfHardcore Succubus.ase"),
    # Sa forme humaine (n° 54 habillée, n° 53 dénudée) : pas de fichier Aseprite, les rangées lues à l'œil (repos au
    # fouet 13, marche au fouet 16, coup de fouet 14-15, coup de pied 22-23, touchée 21, mort 9-10).
    Foe("human", "Succube (forme humaine)", [("", SU + "GandalfHardcore Succubus Human Form sheet.png")],
        dict(idle=R(13), walk=R(16), attack=RR(14, 15), attack2=RR(22, 23), hurt=R(21), death=RR(9, 10))),
    Foe("human_bare", "Succube (forme humaine, dénudée)", [("", SU + "GandalfHardcore Succubus Human Form no Brasheet.png")],
        dict(idle=R(13), walk=R(16), attack=RR(14, 15), attack2=RR(22, 23), hurt=R(21), death=RR(9, 10))),
    Foe("morgana", "Morgana", [("", "GandalfHardcore Bonus Succubus Morgana/GandalfHardcore Morgana.png")],
        dict(idle=R(0), walk=SAME, attack=INV("lunge"), death=INV("dissolve"))),
    # -- Forteresse enneigée (les chevaliers du pack en adversaires)
    Foe("knight", "Chevalier", colors("Knighty Knight pack/", "%s knight.png", ["Black", "Red", "Blue", "Green", "Purple", "Yellow"]),
        dict(idle=T("Idle"), walk=T("Walk"), attack=T("Hit"), death=T("death")),
        mode="flat", ase="Knighty Knight pack/Knighty knight pack.aseprite", human=True),
    # Son second coup vient de la planche « Heavy Knight 2 » (n° 71), même grille.
    Foe("heavy", "Chevalier lourd", colors("Heavy Knight/", "%s heavy.png", ["Black", "Red", "Blue", "Green", "Purple", "White"]),
        dict(idle=T("Idle"), walk=T("Walk"), attack=T("Hit"), attack2=("other", "Heavy Knight 2/Heavy Knighty sheet2 black.png", R(0)),
             death=T("death")),
        mode="flat", ase="Heavy Knight/Heavy Knighty pack.aseprite", human=True),
    Foe("samurai", "Samouraï", colors("GandalfHardcore Samurai/", "Samurai Sheet %s.png", ["black", "red", "blue", "green", "purple", "white"]),
        dict(idle=T("Idle"), walk=T("Walk"), attack=T("Idle slash"), attack2=T("Heavy attack"), death=T("Death/Seppuku")),
        mode="tagrows", cols=8, ase="GandalfHardcore Samurai/Samurai.ase", human=True),
    Foe("archer", "Archer", colors("GandalfHardcore Archer/", "GandalfHardcore Archer %s sheet.png", ["black", "red", "blue", "green", "purple", "yellow"]),
        dict(idle=T("Idle"), walk=T("Run"), attack=T("fire"), hurt=T("Getting hit"), death=T("Death")),
        mode="tagrows", cols=11, ase="GandalfHardcore Archer.ase", human=True, flip=True),
    Foe("wizard", "Magicien", colors("GandalfHardcore Wizard/", "%s Wizard sheet.png", ["Black", "Red", "Blue", "Green", "Purple", "White"]),
        dict(idle=T("Idle"), walk=T("Walk"), attack=T("Simple Attack"), death=T("Death")),
        mode="flat", ase="GandalfHardcore Wizard/Wizard character.ase", human=True, flip=True),
    Foe("maid", "Servante d'armes", colors("GandalfHardcore Maid Character 3 Combat/", "Maid Combat Sheet %s.png",
                                           ["black", "red", "blue", "green", "purple", "white"]),
        dict(idle=FL(0, 5), walk=FL(26, 34), attack=FL(10, 17), death=FL(67, 78)), mode="flat", human=True),
    Foe("mounted", "Chevalier à cheval", colors("GandalfHardcore Mounted Knight/", "mounted knight %s.png", ["black", "red", "blue", "green", "purple", "white"]),
        # dans l'ordre des GIF d'aperçu : repos, mange, marche, course, charge, coup de lance, saut, mort ; il regarde à droite
        dict(idle=FL(0, 8), walk=FL(16, 23), attack=FL(35, 41), death=FL(50, 58)), mode="flat", fine=2, flip=True, human=True),
    Foe("krampus", "Krampus", [("", HE + "Krampus.png")], dict(idle=R(0), walk=INV("bob"), attack=INV("lunge"), death=INV("dissolve"))),
    # -- Enfers
    Foe("imp", "Lutin", [("", HE + "Imp.png")], dict(idle=R(3), walk=SAME, attack=INV("lunge"), death=R(4))),
    Foe("burning", "Damné en feu", [("", HE + "Burning Damned.png"), ("bleu", HE + "Burning Damned blue.png")],
        dict(idle=R(0), walk=R(1), attack=R(2), death=R(3))),
    Foe("twisted", "Damné tordu", [("", HE + "Twisted Damned.png")], dict(idle=R(0), walk=R(1), attack=R(2), death=R(3))),
    Foe("demoneye", "Œil démoniaque", [("", HE + "Demon eye.png")], dict(idle=R(0), walk=SAME, attack=INV("lunge"), death=R(1))),
    Foe("olddemon", "Vieux démon", [("", HE + "Old Demon.png"), ("couvert", HE + "Old Demon covered.png")],
        dict(idle=R(0), walk=INV("bob"), attack=INV("lunge"), death=INV("dissolve"))),
    Foe("wingsuccubus", "Succube ailée", [("", "GandalfHardcore Succubus v2/GandalfHardcore Succubus sheet.png")],
        dict(idle=R(0), walk=R(2), attack=R(1), death=INV("dissolve"))),
    Foe("devil", "Diable au chaudron", [("", HE + "The Devil.png")], dict(idle=RR(0, 1, 2, 3), walk=SAME, attack=INV("lunge"),
                                                                        death=INV("dissolve")), fine=2),
    Foe("mother", "Mère des succubes", [("", "GandalfHardcore Bonus Succubus Mother/GandalfHardcore Succubus Mother.png")],
        dict(idle=RR(*range(10)), walk=SAME, attack=INV("lunge"), death=INV("dissolve"))),
    # -- Boss de l'ancienne version (pack Legacy) : ("px", fichier de la bibliothèque, dessin) ; ("png", dossier) pour
    # le crâne dans ses flammes, que le jeu n'avait pas. Ce qui manque est inventé comme pour les autres.
    Foe("toad", "Crapaud mutant", [], dict(idle=PX("aventure_heros_et_monstres", "toad"), walk=PX("monstres_animes", "toad_walk"),
                                          attack=PX("monstres_animes", "toad_attack"), death=INV("dissolve")), mode="legacy", flip=True),
    Foe("ogre", "Ogre", [], dict(idle=PX("aventure_heros_et_monstres", "ogre"), walk=PX("monstres_animes", "ogre_walk"),
                                attack=PX("monstres_animes", "ogre_attack"), death=INV("dissolve")), mode="legacy"),
    Foe("fireskull", "Crâne de feu", [], dict(idle=("png", "Gothicvania/Characters/Fire-Skull-Files/Sprites/Fire"), walk=SAME,
                                             attack=INV("lunge"), death=INV("dissolve")), mode="legacy"),
    Foe("necro", "Nécromancien", [], dict(idle=PX("monstres_animes", "necro"), walk=PX("monstres_animes", "necro_walk"),
                                         attack=PX("monstres_animes", "necro_attack"), attack2=PX("monstres_animes", "necro_attack2"),
                                         hurt=PX("monstres_animes", "necro_hurt"), death=PX("monstres_animes", "necro_death")),
        mode="legacy", flip=True),
    Foe("bigmummy", "Momie géante", [], dict(idle=PX("aventure_heros_et_monstres", "mummy"), walk=PX("monstres_animes", "mummy_walk"),
                                            attack=PX("monstres_animes", "mummy_attack"), death=INV("dissolve")), mode="legacy"),
    Foe("bluedragon", "Dragon bleu", [], dict(idle=PX("legacy_mignons", "sunny_dragon"), walk=INV("bob"), attack=INV("lunge"),
                                             death=INV("dissolve")), mode="legacy", fine=2),
    Foe("nightmare", "Cauchemar", [], dict(idle=PX("aventure_heros_et_monstres", "nightmare"), walk=PX("monstres_animes", "nightmare_walk"),
                                          attack=PX("monstres_animes", "nightmare_attack"), death=INV("dissolve")), mode="legacy"),
    Foe("demon", "Démon", [], dict(idle=PX("legacy_gothique", "demon_idle"), walk=INV("bob"),
                                  attack=PX("legacy_gothique", "demon_demonattackbreath"), attack2=PX("legacy_gothique", "demon_demonattack"),
                                  death=INV("dissolve")), mode="legacy", fine=2),
    Foe("dragon", "Dragon", [], dict(idle=PX("aventure_heros_et_monstres", "dragon"), walk=PX("monstres_animes", "dragon_walk"),
                                    attack=PX("monstres_animes", "dragon_attack"), attack2=PX("monstres_animes", "dragon_attack2"),
                                    death=INV("dissolve")), mode="legacy"),
]
BY_KEY = {f.key: f for f in FOES}

# Six biomes : six ennemis, puis les boss (le premier pour les étages 1 à 50, le second pour 51 à 100).
BIOMES = [
    ("Prairie", ["slime", "rat", "mushroom", "plant", "goblin", "brigand"], ["orc"],
     "boss des étages 1 à 50 : la guerrière, déjà dans le jeu"),
    ("Forêt sombre", ["bat", "mosquito", "eye", "tree", "flies", "lamia"], ["spider", "plague"], ""),
    ("Crypte", ["skeleton", "zombie", "candle", "bloated", "damned", "damnee"], ["bigskull", "vampire"], ""),
    ("Désert", ["scarab", "mummy", "burnskull", "mine", "head", "eisheth"], ["succubus", "morgana"], ""),
    ("Forteresse enneigée", ["knight", "heavy", "samurai", "archer", "wizard", "maid"], ["mounted", "krampus"],
     "à la place de la Glace : les chevaliers du pack en adversaires"),
    ("Enfers", ["imp", "burning", "twisted", "demoneye", "olddemon", "wingsuccubus"], ["devil", "mother"], ""),
]

# « stand » : un repos debout qui ne sert qu'à poser les pieds (la succube en vol flotte au-dessus) ; pas écrit.
ORDER = ["stand", "idle", "walk", "attack", "attack2", "hurt", "death"]
LABEL = dict(stand="debout (repère)", idle="repos", walk="marche", attack="attaque", attack2="2e attaque", hurt="touché", death="mort")


# ---- lecture des planches ------------------------------------------------------------------------------------------
def solid(img):
    return img.getchannel("A").point(lambda a: 255 if a > 8 else 0).getbbox()


def guess(img):
    """La plus petite case dont les bords ne coupent presque aucun dessin."""
    img = img.convert("RGBA")
    W, H = img.size
    px = img.getchannel("A").point(lambda a: 255 if a > 8 else 0).load()

    def crossing(cw, ch):
        hits = total = 0
        for k in range(1, W // cw):
            for y in range(H):
                total += 1
                hits += px[k * cw, y] and px[k * cw - 1, y] and 1 or 0
        for k in range(1, H // ch):
            for x in range(W):
                total += 1
                hits += px[x, k * ch] and px[x, k * ch - 1] and 1 or 0
        return hits / max(total, 1)

    ws = [d for d in range(16, W + 1) if W % d == 0]
    hs = [d for d in range(16, H + 1) if H % d == 0]
    for cw, ch in sorted(((a, b) for a in ws for b in hs if .25 <= a / b <= 4), key=lambda c: c[0] * c[1]):
        if (W // cw) * (H // ch) <= 400 and crossing(cw, ch) <= .002:
            return cw, ch
    return W, H


def pad(cell):
    out = Image.new("RGBA", (cell.width + 2 * PAD, cell.height + 2 * PAD), (0, 0, 0, 0))
    out.paste(cell, (PAD, PAD))
    return out


def grid(img, cw, ch):
    """Toutes les cases, rangée par rangée (None pour une case vide)."""
    return [[(lambda c: pad(c) if solid(c) else None)(img.crop((c * cw, r * ch, (c + 1) * cw, (r + 1) * ch)))
             for c in range(img.width // cw)] for r in range(img.height // ch)]


def ase_tags(path):
    """Les étiquettes d'un fichier Aseprite, dans l'ordre : [(nom, première image, dernière image)]."""
    data = open(path, "rb").read()
    frames = struct.unpack_from("<IHH", data, 0)[2]
    pos, tags = 128, []
    for _ in range(frames):
        fbytes, _m, old, _d, _r, new = struct.unpack_from("<IHHH2sI", data, pos)
        p = pos + 16
        for _c in range(new or old):
            size, kind = struct.unpack_from("<IH", data, p)
            if kind == 0x2018:
                q = p + 6 + 10
                for _t in range(struct.unpack_from("<H", data, p + 6)[0]):
                    a, b = struct.unpack_from("<HH", data, q)
                    q += 17
                    n = struct.unpack_from("<H", data, q)[0]
                    tags.append((data[q + 2:q + 2 + n].decode("utf-8", "replace"), a, b))
                    q += 2 + n
            p += size
        pos += fbytes
    return tags


class Sheet:
    """Une planche lue selon le mode de son ennemi ; [take] rend les images d'une spec."""

    def __init__(self, pack, foe, rel, main=None):
        img = Image.open(os.path.join(pack, rel)).convert("RGBA")
        self.cw, self.ch = (main.cw, main.ch) if main else guess(img)
        self.cells = grid(img, self.cw, self.ch)
        self.rows = [[c for c in row if c is not None] for row in self.cells]
        self.rows = [r for r in self.rows if r]
        self.flat = [c for row in self.cells for c in row]
        self.foe, self.pack = foe, pack
        self.tags = ase_tags(os.path.join(pack, foe.ase)) if foe.ase else []
        if foe.mode == "tagrows":
            self.tagged, i = {}, 0
            for name, a, b in self.tags:
                n = b - a + 1
                frames = [c for row in self.rows[i:i + (n + foe.cols - 1) // foe.cols] for c in row][:n]
                self.tagged[name] = frames
                i += (n + foe.cols - 1) // foe.cols

    def take(self, spec):
        k = spec[0]
        if k == "r":
            row = self.rows[spec[1]]
            return row[spec[2]:spec[3]] if spec[2] is not None else list(row)
        if k == "rr":
            return [c for r in spec[1] for c in self.rows[r]]
        if k == "f":
            return [c for c in self.flat[spec[1]:spec[2]] if c is not None]
        if k == "t":
            if self.foe.mode == "tagrows":
                return self.tagged[spec[1]]
            name, a, b = next(t for t in self.tags if t[0] == spec[1])
            return [c for c in self.flat[a:b + 1] if c is not None]
        raise ValueError(spec)


# ---- animations inventées ------------------------------------------------------------------------------------------
def moved(img, dx, dy, bright=0.0):
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    src = img
    if bright:
        white = Image.new("RGBA", img.size, (255, 250, 235, 255))
        src = Image.composite(Image.blend(img, white, bright), img, img.getchannel("A").point(lambda a: 255 if a > 8 else 0))
    out.paste(src, (dx, dy), src)
    return out


def lunge(base):
    """Un élan vers la gauche (vers le héros) : recul, bond, coup (un peu éclairci), retour."""
    steps = [(0, 0, 0), (2, 0, 0), (3, -1, 0), (-2, -1, 0), (-7, 0, .35), (-8, 0, .2), (-6, 0, 0), (-3, 0, 0), (-1, 0, 0)]
    return [moved(base[i % len(base)], dx, dy, b) for i, (dx, dy, b) in enumerate(steps)]


def hop(base):
    return [moved(base[i % len(base)], 0, dy) for i, dy in enumerate([0, -2, -4, -5, -4, -2, 0, 1])]


def bob(base):
    return [moved(base[i % len(base)], 0, dy) for i, dy in enumerate([0, -1, -1, 0, 0, -1, -1, 0])]


def dissolve(base, seed):
    """Éclair blanc, puis chaque pixel part en cendre : il monte un peu, retombe, s'assombrit et disparaît."""
    rnd = random.Random(seed)
    f0 = base[-1] if len(base) > 1 else base[0]
    W, H = f0.size
    px = f0.load()
    dots = []
    for y in range(H):
        for x in range(W):
            c = px[x, y]
            if c[3] > 8:
                dots.append([x, y, rnd.uniform(-1.1, 1.1), rnd.uniform(-2.2, -.2), c, rnd.random()])
    out = [f0, moved(f0, 0, 0, 1.0), moved(f0, 0, 0, .6)]
    for t in range(1, 8):
        f = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        fp = f.load()
        for d in dots:
            if d[5] < t / 8:
                continue
            x = d[0] + d[2] * t * 1.6
            y = d[1] + d[3] * t * 1.4 + .32 * t * t
            k = min(1.0, t / 5)
            c = d[4]
            col = tuple(int(c[j] * (1 - k) + (34, 26, 36)[j] * k) for j in range(3)) + (255,)
            xi, yi = int(round(x)), int(round(y))
            if 0 <= xi < W and 0 <= yi < H and (t < 3 or (xi + yi + t) % 2 == 0):
                fp[xi, yi] = col
        out.append(f)
    return out


# ---- couleurs ------------------------------------------------------------------------------------------------------
def ramps():
    text = open(os.path.join(REPO, "app/src/main/java/com/Atom2Universe/app/games/pixel/PxRamps.kt"), encoding="utf-8").read()
    out = []
    for name, body in re.findall(r"val (\w+) = ramp\(([^)]*)\)", text):
        out.append((name, [tuple(int(h[i:i + 2], 16) for i in (2, 4, 6)) for h in re.findall(r"0x[0-9a-fA-F]{6}", body)]))
    return out


RAMPS = ramps()


def hsv(c):
    return colorsys.rgb_to_hsv(c[0] / 255, c[1] / 255, c[2] / 255)


def lum(c):
    return .299 * c[0] + .587 * c[1] + .114 * c[2]


def groups(frames):
    """Les matières du dessin : ses couleurs regroupées par teinte, de la plus étendue à la plus petite."""
    count = {}
    for f in frames:
        for c in f.getdata():
            if c[3] > 8:
                count[c[:3]] = count.get(c[:3], 0) + 1
    total = sum(count.values())
    colored, neutral = [], []
    for c, n in count.items():
        h, s, v = hsv(c)
        if s < .16 or v < .12:
            neutral.append((c, n))
        else:
            colored.append((h * 360, c, n))
    colored.sort()
    gs, cur = [], []
    for h, c, n in colored:
        if cur and h - cur[-1][0] > 26:
            gs.append(cur)
            cur = []
        cur.append((h, c, n))
    if cur:
        gs.append(cur)
    if len(gs) > 1 and gs[0][0][0] + 360 - gs[-1][-1][0] <= 26:
        gs[0] = gs.pop() + gs[0]
    out = []
    for g in gs:
        n = sum(x[2] for x in g)
        hue = math.degrees(math.atan2(sum(math.sin(math.radians(x[0])) * x[2] for x in g),
                                      sum(math.cos(math.radians(x[0])) * x[2] for x in g))) % 360
        s = sum(hsv(x[1])[1] * x[2] for x in g) / n
        v = sum(hsv(x[1])[2] * x[2] for x in g) / n
        out.append(dict(colors=[x[1] for x in g], share=n / total, hue=hue,
                        skin=8 <= hue <= 42 and .18 <= s <= .7 and v >= .5))
    light = [(c, n) for c, n in neutral if hsv(c)[2] >= .22]
    if sum(g["share"] for g in out) < .35 and light:  # dessin surtout gris (os, armure) : ses gris deviennent une matière
        out.append(dict(colors=[c for c, _ in light], share=sum(n for _, n in light) / total, hue=None, skin=False))
    return sorted(out, key=lambda g: -g["share"])


def ramp_map(cols, ramp):
    lums = sorted(set(round(lum(c)) for c in cols))
    lo, hi = lums[0], lums[-1]
    rl = [lum(r) for r in ramp]
    i0 = min(range(6), key=lambda i: abs(rl[i] - lo))
    i1 = min(range(6), key=lambda i: abs(rl[i] - hi))
    need = min(3, len(lums) - 1)
    while i1 - i0 < need:
        if i1 < 5:
            i1 += 1
        else:
            i0 -= 1
    return {c: ramp[int(round(i0 + (0 if hi == lo else (lum(c) - lo) / (hi - lo)) * (i1 - i0)))] for c in cols}


# L'ordre où l'on essaie les rampes pour la matière principale : les familles de teintes alternent.
DIVERSE = ["VIOLET", "JADE", "FIRE", "ICE", "ROSE", "AMBER", "TEAL", "NAVY", "RED", "GREEN", "ARCANE", "COPPER",
           "SILVER", "TAN", "STEEL", "SLATE"]
GREYS = {"SILVER", "STEEL", "SLATE", "INK"}


def ramp_hue(ramp):
    h, s, _v = hsv(ramp[3])
    return h * 360 if s > .2 else None


def far(a, b, gap):
    return a is None or b is None or min(abs(a - b), 360 - abs(a - b)) >= gap


def recolor_plans(foe, frames, n):
    """[n] habillages : chaque matière principale (jusqu'à trois, plus de 4 % du dessin) prend une rampe de PxRamps.
    La matière principale change de famille de teinte d'un habillage à l'autre (et quitte la sienne) ; la peau des
    humains ([Foe.human]) ne change pas."""
    gs = [g for g in groups(frames) if not (foe.human and g["skin"])]
    gs = ([g for g in gs if g["share"] >= .04] or [g for g in gs if g["share"] >= .01])[:3]
    if not gs:
        return []
    rnd = random.Random(foe.key)
    byname = dict(RAMPS)
    start = rnd.randrange(len(DIVERSE))
    tries = DIVERSE[start:] + DIVERSE[:start]
    mains, grey = [], False
    for name in tries:
        h = ramp_hue(byname[name])
        if not far(h, gs[0]["hue"], 40) or any(not far(h, ramp_hue(byname[m]), 50) for m in mains):
            continue
        if name in GREYS:
            if grey:
                continue
            grey = True
        mains.append(name)
    mains += [m for m in tries if m not in mains]
    plans = []
    for k in range(n):
        table, used = {}, [mains[k]]
        table.update(ramp_map(gs[0]["colors"], byname[mains[k]]))
        for g in gs[1:]:
            pool = [r for r in byname if r not in used and r != "INK" and far(ramp_hue(byname[r]), ramp_hue(byname[used[0]]), 60)]
            name = rnd.choice(pool)
            used.append(name)
            table.update(ramp_map(g["colors"], byname[name]))
        plans.append(("-".join(u.lower() for u in used), table))
    return plans


def apply(img, table):
    out = img.copy()
    p = out.load()
    for y in range(out.height):
        for x in range(out.width):
            c = p[x, y]
            if c[3] > 8 and c[:3] in table:
                p[x, y] = table[c[:3]] + (c[3],)
    return out


# ---- chargement d'un ennemi ---------------------------------------------------------------------------------------
_PIECES = []


def pieces():
    """Les calques de nos héros (gandalf_heros.txt) : {nom: images} et {nom: (ax, ay)}."""
    if not _PIECES:
        text = open(os.path.join(REPO, "app/src/main/assets/pixel/personnages/gandalf_heros.txt"), encoding="utf-8").read()
        _PIECES.append(dict(pxpack.parse(text)))
        _PIECES.append({m.group(1): (int(m.group(5)), int(m.group(6)))
                        for m in re.finditer(r"^@(\S+) (\d+) (\d+) (\d+) (\d+) (\d+)", text, re.M)})
    return _PIECES


def load_pieces(foe):
    """Un adversaire fait de nos pièces de personnage : chaque habillage teint ses calques (rampes de PxRamps) ;
    toutes les animations viennent du pack (coup d'épée, touché puis chute)."""
    frames, anchors = pieces()
    first = foe.layers[0][0]
    ext = [0, 0, 0, 0]
    for name, _r in foe.anims.values():
        im = frames["gh_%s_%s" % (first, name)][0]
        ax, ay = anchors["gh_%s_%s" % (first, name)]
        ext = [max(ext[0], ax), max(ext[1], ay), max(ext[2], im.width - ax), max(ext[3], im.height - ay)]
    W, H = ext[0] + ext[2] + 2 * PAD, ext[1] + ext[3] + 2 * PAD
    byname = dict(RAMPS)
    out = []
    for label, outfit in foe.outfits:
        tables = {}
        for layer, key in foe.layers:
            if key in outfit:
                cols = {c[:3] for name, _r in foe.anims.values() for f in frames["gh_%s_%s" % (layer, name)]
                        for c in f.getdata() if c[3] > 8}
                tables[layer] = ramp_map(sorted(cols), byname[outfit[key]])
        anims = {}
        for a in ORDER:
            if a not in foe.anims:
                continue
            name, rng = foe.anims[a]
            idx = range(*rng) if rng else range(len(frames["gh_%s_%s" % (first, name)]))
            seq = []
            for i in idx:
                f = Image.new("RGBA", (W, H), (0, 0, 0, 0))
                for layer, _k in foe.layers:
                    im = frames["gh_%s_%s" % (layer, name)][i]
                    if layer in tables:
                        im = apply(im, tables[layer])
                    ax, ay = anchors["gh_%s_%s" % (layer, name)]
                    f.alpha_composite(im, (PAD + ext[0] - ax, PAD + ext[1] - ay))
                seq.append(f)
            anims[a] = seq
        out.append((label, anims))
    return out, set()


_LIB = {}


def lib(name):
    """Un fichier de personnages de la bibliothèque du jeu : {dessin: (images, ax, ay)}."""
    if name not in _LIB:
        text = open(os.path.join(REPO, "app/src/main/assets/pixel/personnages", name + ".txt"), encoding="utf-8").read()
        heads = {m.group(1): (int(m.group(2)), int(m.group(3)))
                 for m in re.finditer(r"^@(\S+) \d+ \d+ \d+ (-?\d+) (-?\d+)", text, re.M)}
        _LIB[name] = {k: (v, *heads[k]) for k, v in pxpack.parse(text)}
    return _LIB[name]


def flipped(frames):
    return [f.transpose(Image.FLIP_LEFT_RIGHT) for f in frames]


def invent(anims, foe, sheet=None):
    """Les animations « same » et « inv » de [foe], faites d'après les autres (déjà tournées vers la gauche : l'élan
    va vers le héros) ; rend celles qui sont inventées."""
    invented = set()
    for a in ORDER:
        spec = foe.anims.get(a)
        if spec is None:
            continue
        if spec[0] == "same":
            anims[a] = anims[spec[1]]
        elif spec[0] == "inv":
            src = anims[spec[2]] if isinstance(spec[2], str) else sheet.take(spec[2])
            if not isinstance(spec[2], str) and foe.flip:
                src = flipped(src)
            kind = spec[1]
            anims[a] = lunge(src) if kind == "lunge" else hop(src) if kind == "hop" else bob(src) if kind == "bob" \
                else dissolve(anims["idle"], foe.key)
            invented.add(a)
    return invented


def load_legacy(foe):
    """Un boss de l'ancienne version : ses dessins de la bibliothèque (ou les images du pack Legacy), posés dans un
    même cadre, leurs points des pieds confondus ; ce qui manque est inventé."""
    raw = {}
    for a in ORDER:
        spec = foe.anims.get(a)
        if spec is None or spec[0] in ("same", "inv"):
            continue
        if spec[0] == "px":
            raw[a] = lib(spec[1])[spec[2]]
        else:
            files = sorted(os.listdir(os.path.join(LEGACY, spec[1])), key=lambda n: int(re.sub(r"\D", "", n) or 0))
            fs = [Image.open(os.path.join(LEGACY, spec[1], n)).convert("RGBA") for n in files if n.lower().endswith(".png")]
            b = box_of(fs)
            raw[a] = (fs, (b[0] + b[2]) // 2, b[3])
    ext = [0, 0, 0, 0]
    for fs, ax, ay in raw.values():
        w, h = fs[0].size
        ext = [max(ext[0], ax), max(ext[1], ay), max(ext[2], w - ax), max(ext[3], h - ay)]
    W, H = ext[0] + ext[2] + 2 * PAD, ext[1] + ext[3] + 2 * PAD
    anims = {}
    for a, (fs, ax, ay) in raw.items():
        seq = []
        for f in fs:
            c = Image.new("RGBA", (W, H), (0, 0, 0, 0))
            c.alpha_composite(f.convert("RGBA"), (PAD + ext[0] - ax, PAD + ext[1] - ay))
            seq.append(c)
        anims[a] = flipped(seq) if foe.flip else seq
    invented = invent(anims, foe)
    return [("", {a: anims[a] for a in ORDER if a in anims})], invented


def load(pack, foe):
    """Les variantes du pack de [foe] : [(nom, {animation: images})], et quelles animations sont inventées."""
    if foe.mode == "pieces":
        return load_pieces(foe)
    if foe.mode == "legacy":
        return load_legacy(foe)
    out, main = [], None
    invented = set()
    for n, (label, rel) in enumerate(foe.files):
        sheet = Sheet(pack, foe, rel, main)
        main = main or sheet
        anims = {}
        for a in ORDER:
            spec = foe.anims.get(a)
            if spec is None or spec[0] in ("same", "inv"):
                continue
            if spec[0] == "other":
                # Une animation d'une autre planche de même grille (le second coup du chevalier lourd) : seulement
                # pour la première couleur, les autres la repeignent par correspondance.
                if n == 0:
                    anims[a] = Sheet(pack, Foe("x", "x", [], {}), spec[1], main).take(spec[2])
            else:
                anims[a] = sheet.take(spec)
        if foe.flip:
            anims = {a: flipped(fs) for a, fs in anims.items()}
        invented |= invent(anims, foe, sheet)
        out.append((label, {a: anims[a] for a in ORDER if a in anims}))
    return out, invented


def same_shape(base, other):
    """Une variante n'est qu'une autre couleur si ses images couvrent les mêmes pixels (pas un habit en plus)."""
    diff = total = 0
    for a, fs in base.items():
        for f, g in zip(fs, other.get(a, [])):
            fa, ga = f.getchannel("A").point(lambda v: 255 if v > 8 else 0), g.getchannel("A").point(lambda v: 255 if v > 8 else 0)
            total += sum(1 for v in fa.getdata() if v)
            diff += sum(1 for p, q in zip(fa.getdata(), ga.getdata()) if p != q)
    return total > 0 and diff <= total * .02


# Ceux dont les couleurs se complètent de rampes PxRamps (sa demande : « sauf le slime, il se colorie bien »).
RAMPED = {"slime"}


def variants(pack, foe, total=6):
    """Les couleurs du pack (celles qui ne changent que la couleur, [total] au plus) ; le slime se complète
    d'habillages PxRamps (trois couleurs du pack, puis trois rampes)."""
    own, invented = load(pack, foe)
    if foe.mode in ("pieces", "legacy"):
        return own, invented
    if foe.key not in RAMPED:
        base = own[0][1]
        return ([own[0]] + [v for v in own[1:] if same_shape(base, v[1])])[:total], invented
    own = own[:3]
    base = own[0][1]
    frames = [f for fs in base.values() for f in fs]
    plans = recolor_plans(foe, frames, total - len(own))
    cache = {}
    out = list(own)
    for name, table in plans:
        out.append((name, {a: [cache.setdefault((id(f), name), apply(f, table)) for f in fs] for a, fs in base.items()}))
    return out, invented


# ---- aperçus -------------------------------------------------------------------------------------------------------
FONT = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 15)
SMALL = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 12)
BG = (52, 62, 58, 255)


def box_of(frames):
    b = None
    for f in frames:
        s = solid(f)
        if s:
            b = s if b is None else (min(b[0], s[0]), min(b[1], s[1]), max(b[2], s[2]), max(b[3], s[3]))
    return b


def gif(foe, vs, invented, path):
    """Un GIF : chaque couleur côte à côte, qui enchaînent repos, marche, attaque, (touché), mort."""
    base = vs[0][1]
    order = [a for a in ORDER if a in base]
    box = box_of([f for a in order for v in vs for f in v[1][a]])
    rest = box_of(base["idle"])
    s = 2 // foe.fine
    bw, bh = (box[2] - box[0]) * s, (box[3] - box[1]) * s
    cw, ch = bw + 18, bh + 20
    cols = max(1, min(len(vs), 1260 // cw))
    rows = (len(vs) + cols - 1) // cols
    W, H = max(cols * cw, 420), rows * ch + 30
    reps = dict(idle=2, walk=2, attack=2, hurt=1, death=1)
    timeline = []
    for a in order:
        n = len(base[a])
        for _ in range(reps[a]):
            timeline += [(a, i, 100) for i in range(n)]
    timeline += [("death", len(base["death"]) - 1, 400)]
    frames, durations = [], []
    for a, i, ms in timeline:
        page = Image.new("RGBA", (W, H), BG)
        d = ImageDraw.Draw(page)
        tag = LABEL[a] + (" (inventée)" if a in invented else "")
        d.text((8, 5), "%s — %s" % (foe.name, tag), font=FONT, fill=(255, 238, 190))
        for k, (name, anims) in enumerate(vs):
            x0, y0 = (k % cols) * cw + 9, (k // cols) * ch + 30
            fs = anims[a]
            f = fs[i % len(fs)].crop(box)
            f = f.resize((f.width * s, f.height * s), Image.NEAREST)
            gy = y0 + (rest[3] - box[1]) * s
            d.line((x0, gy, x0 + bw, gy), fill=(78, 92, 84))
            page.alpha_composite(f, (x0, y0))
            if name:
                d.text((x0, y0 + bh + 2), name, font=SMALL, fill=(190, 200, 190))
        frames.append(page.convert("RGB").quantize(colors=255, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE))
        durations.append(ms)
    frames[0].save(path, save_all=True, append_images=frames[1:], duration=durations, loop=0, disposal=1)


def hero():
    """Notre héros des « Nouveaux dessins », au repos, tourné vers la droite : pour juger les tailles."""
    D = dict(pxpack.read(os.path.join(REPO, "app/src/main/assets/pixel/personnages/gandalf_heros.txt")))
    f = None
    for layer in ("m_skin", "m_pants", "m_mail", "m_boots", "m_hair", "m_sword"):
        img = D["gh_%s_idle" % layer][0]
        f = Image.new("RGBA", img.size, (0, 0, 0, 0)) if f is None else f
        f.alpha_composite(img)
    f = f.transpose(Image.FLIP_LEFT_RIGHT)
    return f.crop(solid(f))


def biome_sheet(title, foes, bosses, note, loaded, path):
    """Une planche : chaque ennemi du biome (repos, ses couleurs) à côté du héros, à l'échelle du jeu (×2)."""
    S = 2
    hr = hero()
    rows = []
    for key in foes + bosses:
        foe = BY_KEY[key]
        vs, invented = loaded[key]
        imgs = []
        for name, anims in vs:
            f = anims["idle"][0]
            f = f.crop(solid(f))
            imgs.append(f.resize((f.width * S // foe.fine, f.height * S // foe.fine), Image.NEAREST))
        rows.append((foe, key in bosses, invented, imgs))
    W = 40 + hr.width * S + 30 + max(sum(i.width + 14 for i in r[3]) for r in rows) + 10
    W = max(W, 900)
    heights = [max(BAND * S, max(i.height for i in r[3])) + 34 for r in rows]
    H = 70 + sum(heights)
    page = Image.new("RGBA", (W, H), BG)
    d = ImageDraw.Draw(page)
    d.text((12, 8), title, font=ImageFont.truetype("C:/Windows/Fonts/segoeuib.ttf", 24), fill=(255, 238, 190))
    if note:
        d.text((14, 42), note, font=SMALL, fill=(200, 210, 200))
    y = 70
    for (foe, boss, invented, imgs), rh in zip(rows, heights):
        base = y + rh - 8
        d.rectangle((12, base - BAND * S, 16, base), fill=(90, 110, 100))
        h = hr.resize((hr.width * S, hr.height * S), Image.NEAREST)
        page.alpha_composite(h, (24, base - h.height))
        x = 40 + hr.width * S
        label = foe.name + ("  — boss" if boss else "") + ("  — couche fine" if foe.fine == 2 else "")
        if invented:
            label += "   (inventé : " + ", ".join(LABEL[a] for a in ORDER if a in invented) + ")"
        d.text((x, y + 2), label, font=FONT, fill=(255, 238, 190) if boss else (235, 240, 230))
        for im in imgs:
            page.alpha_composite(im, (x, base - im.height))
            x += im.width + 14
        d.line((10, base + 1, W - 10, base + 1), fill=(70, 84, 76))
        y += rh
    img = page.convert("RGB")
    for _ in range(8):  # une planche ouverte dans une visionneuse ne s'écrit pas : on réessaie un peu
        try:
            img.save(path, quality=95, method=3)
            return
        except OSError:
            time.sleep(1.5)
    alt = path.replace(".webp", "_nouvelle.webp")
    img.save(alt, quality=95, method=3)
    print("planche ouverte ailleurs, écrite sous", alt)


# ---- écriture pour le jeu ------------------------------------------------------------------------------------------
# Les ennemis déjà dans le jeu (style « Nouveaux dessins »), monde par monde : la Prairie d'abord (pilote).
# Les six mondes (sa répartition du 22/11 au soir), dans l'ordre des places de RpgArt.GH_FOES : quatre ordinaires,
# deux boss, deux ordinaires. Les zombies et les succubes à deux allures alternent d'un combat à l'autre.
GAME = ["slime", "rat", "plant", "mushroom", "goblin", "brigand", "toad",
        "lamia", "bat", "orc", "pumpkin", "plague", "mosquito", "spider", "ogre",
        "skeleton", "eye", "bloated", "flies", "zombie1", "zombie2", "zombie3", "zombie4", "head", "fireskull", "necro",
        "mummy", "scarab", "mimic", "mine", "wingsuccubus", "burnskull", "bigmummy", "bluedragon",
        "knight", "samurai", "heavy", "human", "human_bare", "pale", "pale_fly", "mounted", "nightmare",
        "damnee", "imp", "burning", "demoneye", "twisted", "succubus", "succubus_fly", "demon", "dragon"]
GAME_FILE = "personnages/gandalf_ennemis"
# Ceux qui gardent leurs couleurs à tous les étages (sa demande du 22/11 : « les couleurs sont pas très jolies, garde
# juste celle de base sur les ennemis, sauf le slime ») : pas d'habillages dans RpgFoeTables. Les autres changent
# avec les couleurs du pack seulement (« toutes ses couleurs » pour le gobelin et le squelette).
PLAIN = {"rat", "plant", "mushroom", "brigand", "plague"}
TABLES = os.path.join(REPO, "app/src/main/java/com/Atom2Universe/app/crypto/rpg/ui/RpgFoeTables.kt")


def correspondence(base, other):
    """Couleur pour couleur : ce que devient chaque couleur du dessin de base dans une autre variante (même dessin)."""
    count = {}
    for a, fs in base.items():
        for f, g in zip(fs, other.get(a, [])):
            for p, q in zip(f.getdata(), g.getdata()):
                if p[3] > 8 and q[3] > 8:
                    d = count.setdefault(p[:3], {})
                    d[q[:3]] = d.get(q[:3], 0) + 1
    return {c: max(d, key=d.get) for c, d in count.items()}


def export(pack):
    """`assets/pixel/personnages/gandalf_ennemis.txt` (dessins `ge_<clé>_<animation>`, un cadre et un point des pieds
    communs à toutes les animations d'un ennemi) et `RpgFoeTables.kt` (l'image où porte son coup, s'il a un « touché »,
    ses cinq habillages en palettes)."""
    parts, hits, hits2, hurt, palettes = [], {}, {}, [], {}
    for k in GAME:
        foe = BY_KEY[k]
        vs, _inv = variants(pack, foe)
        base = vs[0][1]
        box = box_of([f for fs in base.values() for f in fs])
        # Les pieds : sous son repos, ou sous son repos debout s'il vole (il flotte alors au-dessus du chemin).
        feet = box_of(base.get("stand") or base["idle"])
        rest = box_of(base["idle"])
        ax, ay = (feet[0] + feet[2]) // 2 - box[0], feet[3] - box[1]
        drawn = []
        for a, fs in base.items():
            if a == "stand":
                continue
            text = pxpack.encode("ge_%s_%s" % (k, a), [f.crop(box) for f in fs], ax, ay)
            head, body = text.split("\n", 1)
            fields = head.split()
            fields[6], fields[7] = str(rest[2] - rest[0]), str(rest[3] - rest[1])  # sa taille au repos
            drawn.append(" ".join(fields) + "\n" + body)
        parts += drawn

        def reach(att):
            return min(range(len(att)), key=lambda i: (solid(att[i]) or (10 ** 6, 0, 0, 0))[0])  # le plus en avant
        hits[k] = reach(base["attack"])
        if "attack2" in base:
            hits2[k] = reach(base["attack2"])
        if "hurt" in base:
            hurt.append(k)
        palette = sorted({c[:3] for t in drawn for _n, fr in pxpack.parse(t) for f in fr for c in f.getdata() if c[3] > 0})
        rows = [palette]
        for _name, anims in ([] if k in PLAIN else vs[1:6]):
            m = correspondence(base, anims)
            rows.append([m.get(c) or m[min(m, key=lambda q: sum((q[j] - c[j]) ** 2 for j in range(3)))] for c in palette])
        palettes[k] = [" ".join("%02x%02x%02x" % c for c in row) for row in rows]
        print("%-10s %s coup à l'image %d, %d couleurs" % (k, {a: len(fs) for a, fs in base.items()}, hits[k], len(palette)), flush=True)
    kb = pxpack.write(GAME_FILE, ["Les ennemis du pack GandalfHardcore (style « Nouveaux dessins » de l'Aventure).",
                                  "Fait par tools/pixel/convertir_gandalf_ennemis.py --jeu : ne pas modifier à la main.",
                                  "ge_<ennemi>_<idle|walk|attack|attack2|hurt|death>, regardent à gauche."], parts)
    lines = ["package com.Atom2Universe.app.crypto.rpg.ui", "",
             "/** Fait par tools/pixel/convertir_gandalf_ennemis.py --jeu : ne pas modifier à la main. */",
             "internal object RpgFoeTables {",
             "    /** L'image de son coup où il porte (celle où il va le plus loin vers le héros). */",
             "    val HITS = mapOf(" + ", ".join('"%s" to %d' % (k, hits[k]) for k in GAME) + ")",
             "    /** Ceux qui ont un second coup (`ge_<ennemi>_attack2`) : l'image où il porte. */",
             "    val HITS2 = mapOf(" + ", ".join('"%s" to %d' % (k, hits2[k]) for k in GAME if k in hits2) + ")",
             "    /** Ceux qui ont une animation « touché » (`ge_<ennemi>_hurt`). */",
             "    val HURT = setOf(" + ", ".join('"%s"' % k for k in hurt) + ")",
             "    /**",
             "     * Ses habillages, un par palier de dix étages : la palette de ses dessins, puis la même repeinte (variantes du",
             "     * pack, puis rampes de PxRamps) pour les paliers 1 à 5. Le palier 0 garde les couleurs du dessin ; sans habillage",
             "     * (la palette seule), il les garde à tous les étages.",
             "     */",
             "    val COLORS = mapOf("]
    for k in GAME:
        lines.append('        "%s" to arrayOf(' % k)
        lines += ['            "%s",' % row for row in palettes[k]]
        lines.append("        ),")
    lines += ["    )", "}", ""]
    with open(TABLES, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines))
    print("%s.txt : %d Ko" % (GAME_FILE, kb))


if __name__ == "__main__":
    if sys.argv[1] == "--jeu":
        export(sys.argv[2])
        sys.exit(0)
    pack, out = sys.argv[1], sys.argv[2]
    keys = sys.argv[3:] or [f.key for f in FOES]
    os.makedirs(os.path.join(out, "gifs"), exist_ok=True)
    loaded = {}
    for k in keys:
        foe = BY_KEY[k]
        vs, invented = variants(pack, foe)
        loaded[k] = (vs, invented)
        gif(foe, vs, invented, os.path.join(out, "gifs", "%s.gif" % foe.name.replace("'", "").replace(" ", "_")))
        counts = {a: len(fs) for a, fs in vs[0][1].items()}
        print("%-14s %s inventé=%s" % (k, counts, sorted(invented)), flush=True)
    for n, (title, foes, bosses, note) in enumerate(BIOMES):
        if all(k in loaded for k in foes + bosses):
            biome_sheet(title, foes, bosses, note, loaded,
                        os.path.join(out, "%d_%s.webp" % (n + 1, title.replace(" ", "_"))))
