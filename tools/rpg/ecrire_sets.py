"""Écrit les sets d'équipement de l'Aventure : à quel set va chaque dessin, l'écriture de chaque set, son bonus.

    python -I tools/rpg/ecrire_sets.py "<dossier noms_objets>"

Le dossier est celui du tableau des noms, hors du dépôt (Documents NON commit du projet\\Atom2Universe\\idle_rpg\\
noms_objets) : son noms.csv dit le set de chaque dessin, son outils\\ensembles.py les gabarits des noms des sets.

Chaque set a (table STYLES, ci-dessous) :
- son écriture (28/11/2026, sa demande : « chaque set reconnaissable rien qu'à la façon dont il est écrit ») : une
  police (res/font/rpg_set_<police>.ttf, libres OFL, venues de Google Fonts), une couleur et un effet : plain, glow
  (halo de la couleur 2), outline (contour de la couleur 2), shadow (ombre portée), grad (dégradé vers la couleur 2) ;
- son bonus, un seul palier (sa demande) : un set ordinaire donne un petit bonus de stat avec 2 pièces portées
  (sa valeur : RpgSets.value) ; le set d'un dieu ou d'une légende demande 3 pièces et lance un sort à lui :
  HIT (dégâts, une part de l'attaque), DRAIN (dégâts, et autant de vie rendue que la moitié), HEAL (vie rendue, une
  part de la vie), WARD (bouclier, une part de la vie), à intervalle fixe, avec ses effets PxVfx.

Écrit :
- app/.../crypto/rpg/engine/RpgSets.kt : les sets pour le moteur (seuil, bonus, sort) ;
- app/.../crypto/rpg/ui/RpgSetLooks.kt : le set de chaque dessin, l'écriture et les effets du sort de chaque set ;
- res/values(-fr)/strings_rpg_sets.xml : le nom de chaque set (« Set du chasseur », « Hunter's Set »).
"""
import csv
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from ecrire_noms import PACK, SLOTS, designs, android  # noqa: E402

MAIN = os.path.join(HERE, "..", "..", "app", "src", "main")
KT = os.path.join(MAIN, "java", "com", "Atom2Universe", "app", "crypto", "rpg")
FONTS = os.path.join(MAIN, "res", "font")

# Les bonus des sets ordinaires : la sorte (rang dans RpgAffix), la valeur vient de RpgSets.value.
STATS = {"ATK": "ATTACK", "HP": "HEALTH", "DEF": "DEFENSE", "SPD": "SPEED", "CRIT": "CRIT", "CDMG": "CRIT_DAMAGE",
         "STEAL": "LIFESTEAL", "FIND": "FIND", "GOLD": "GOLD", "ORE": "ORE", "TAP": "TAP", "TAPRATE": "TAP_RATE"}

# Les sorts : (sorte, part, toutes les n secondes). Une vingtaine de % de l'attaque par seconde pour les dégâts,
# comme la Tempête d'une Légendaire (100 % toutes les 4 s) ; moins pour DRAIN, qui soigne aussi.
SPELLS = {
    "fast": ("HIT", .18, 1), "hit": ("HIT", .35, 2), "slow": ("HIT", .70, 4), "heavy": ("HIT", 1.5, 8),
    "drain": ("DRAIN", .25, 2), "heal": ("HEAL", .06, 3), "ward": ("WARD", .15, 5),
}

# Les effets d'un sort : « effet:rampe[:forme] ». Sur le monstre pour HIT et DRAIN, sur le héros pour HEAL et WARD.
FX = ["bolt", "beam", "wave", "meteor", "nova", "blast", "sigil", "skulls", "bones", "spiral", "bubbles", "ripple",
      "firework", "splatter", "slash", "twinkle", "wisp", "poison", "vortex", "crit", "impact", "puff", "confetti", "heal"]
VFX_RAMPS = {"GOLD", "HOT", "SMOKE", "ZAP", "VOID", "RAINBOW", "BLOOD", "BONE", "SHADOW", "ASH", "MIST", "NEON"}
PX_RAMPS = {"NAVY", "GREEN", "TAN", "AMBER", "RED", "VIOLET", "INK", "SLATE", "SILVER", "STEEL", "ICE", "FIRE", "JADE",
            "TEAL", "ARCANE", "COPPER", "ROSE"}
SHAPES = {"CIRCLE", "TRIANGLE", "SQUARE", "DIAMOND", "STAR", "HEART", "MIXED", "COIN", "LEAF", "SHARD"}
EFFECTS = ["plain", "glow", "outline", "shadow", "grad"]

# clé : (police, couleur, effet, couleur 2, bonus, [effets du sort])
STYLES = {
    # ── Prairie
    "prairie_aventurier": ("caveat", "#C8925A", "plain", None, "HP"),
    "prairie_voyageur": ("macondo", "#D0533F", "plain", None, "SPD"),
    "prairie_berger": ("hennypenny", "#E6D6AA", "plain", None, "DEF"),
    "prairie_haies": ("uncialantiqua", "#5E9C44", "shadow", None, "DEF"),
    "prairie_printemps": ("almendra", "#A8E070", "grad", "#E8C24A", "HP"),
    "prairie_herboriste": ("imfellenglish", "#86CC72", "plain", None, "STEAL"),
    "prairie_rodeur": ("medievalsharp", "#77A84E", "grad", "#D8B24C", "CRIT"),
    "prairie_ronce": ("griffy", "#48B862", "outline", "#1E3A1E", "CDMG"),
    "prairie_mare": ("eater", "#8CCF3C", "glow", "#5FA020", "STEAL"),
    "prairie_couleuvre": ("berkshireswash", "#52B060", "plain", None, "CRIT"),
    "prairie_lion_or": ("cinzeldecorative", "#E8B840", "outline", "#8A2A1A", "GOLD"),
    "prairie_lion_rouge": ("cinzel", "#E0483A", "plain", None, "ATK"),
    "prairie_arene": ("federant", "#CF8A3C", "shadow", None, "TAP"),
    "prairie_champion": ("sancreek", "#E04434", "plain", None, "ATK"),
    "prairie_bricoleur": ("orbitron", "#D08442", "plain", None, "TAPRATE"),
    "prairie_forgeron": ("germaniaone", "#B98048", "shadow", None, "ORE"),
    "prairie_fossoyeur": ("imfellenglishsc", "#DCD6C6", "plain", None, "FIND"),
    "prairie_chaman": ("jimnightshade", "#B57ADA", "plain", None, "CDMG"),
    "prairie_totem": ("rye", "#C0843E", "plain", None, "HP"),
    "prairie_belier": ("modernantiqua", "#DCCCAA", "shadow", None, "DEF"),
    "prairie_trappeur": ("pirataone", "#A88660", "plain", None, "FIND"),
    "prairie_braconnier": ("newrocker", "#A060D0", "glow", "#6A2A9A", "CRIT"),
    "prairie_apiculteur": ("kalam", "#F0B42E", "glow", "#C07A10", "GOLD"),
    "prairie_rebouteux": ("fondamento", "#BC9470", "plain", None, "HP"),
    "prairie_guet": ("grenzegotisch", "#B0B8C2", "plain", None, "DEF"),
    "prairie_colporteur": ("metamorphous", "#C89A62", "plain", None, "GOLD"),
    # ── Forêt
    "foret_bucheron": ("germaniaone", "#C07A40", "shadow", None, "CDMG"),
    "foret_chasseur": ("medievalsharp", "#A8C070", "shadow", None, "ATK"),
    "foret_ours": ("federant", "#B07A50", "shadow", None, "HP"),
    "foret_druide": ("uncialantiqua", "#6CCB7A", "glow", "#2E8A4A", "STEAL"),
    "foret_mousse": ("hennypenny", "#7FAE5A", "plain", None, "DEF"),
    "foret_loup": ("grenzegotisch", "#A9B3BE", "outline", "#6A1A1A", "SPD"),
    "foret_corbeau": ("imfellenglishsc", "#9A82C8", "glow", "#3A2A5A", "FIND"),
    "foret_sorciere": ("griffy", "#B070E0", "grad", "#E8C060", "TAP"),
    "foret_araignee": ("creepster", "#7ED04A", "outline", "#101810", "CRIT"),
    "foret_vampire": ("newrocker", "#D0283A", "glow", "#600010", "STEAL"),
    "foret_crypte": ("imfellenglish", "#A46ACB", "plain", None, "FIND"),
    "foret_ossuaire": ("spectralsc", "#E4DFCF", "glow", "#4AD06A", "DEF"),
    "foret_croquemort": ("fondamento", "#A8927E", "shadow", None, "GOLD"),
    "foret_venin": ("eater", "#6CD03A", "plain", None, "CDMG"),
    "foret_chevalier_noir": ("unifrakturmaguntia", "#C8C8D0", "outline", "#8A1010", "ATK"),
    "foret_croquemitaine": ("jimnightshade", "#E04A3A", "glow", "#600808", "CDMG"),
    "foret_preux": ("cinzel", "#D8DEE6", "shadow", None, "HP"),
    "foret_drakkar": ("pirataone", "#C89050", "shadow", None, "ATK"),
    "foret_sentinelle": ("modernantiqua", "#A8B2BC", "plain", None, "DEF"),
    "foret_maraudeur": ("sancreek", "#D04A3A", "shadow", None, "GOLD"),
    "foret_nain": ("metamorphous", "#D8B048", "grad", "#4A7ACB", "ORE"),
    "foret_arpenteur": ("orbitron", "#C8A050", "plain", None, "FIND"),
    "foret_runique": ("almendra", "#5AA8F0", "glow", "#1A5AC0", "TAP"),
    "foret_malefice": ("macondo", "#A050D0", "glow", "#400060", "CRIT"),
    "foret_belladone": ("greatvibes", "#D070C0", "plain", None, "STEAL"),
    "foret_ecuyer": ("caveat", "#D85A4A", "plain", None, "SPD"),
    "foret_pelerin": ("kalam", "#E0D2A8", "plain", None, "HP"),
    "foret_taureau": ("rye", "#9AA0AA", "shadow", None, "ATK"),
    "foret_lune": ("cinzeldecorative", "#C8D4F8", "glow", "#5A6AD0", "TAPRATE"),
    "foret_nuit": ("berkshireswash", "#6A8AF0", "glow", "#1A2A7A", "SPD"),
    # ── Grotte
    "grotte_mineur": ("rye", "#B08050", "plain", None, "ORE"),
    "grotte_enclume": ("germaniaone", "#A0A8B0", "shadow", None, "DEF"),
    "grotte_cristal": ("audiowide", "#9AD8F8", "glow", "#3A8AD0", "CRIT"),
    "grotte_abysses": ("macondo", "#3AD0C8", "grad", "#1A6AA0", "HP"),
    "grotte_echo": ("spectralsc", "#F0EEF8", "glow", "#8AA0D0", "SPD"),
    "grotte_astrologue": ("fondamento", "#8A9AF0", "grad", "#E8C050", "FIND"),
    "grotte_lune_noire": ("cinzeldecorative", "#5A70D0", "outline", "#0A1030", "CDMG"),
    "grotte_devin": ("almendra", "#4A80E0", "grad", "#E8C050", "GOLD"),
    "grotte_gouffre": ("metamorphous", "#A060D0", "glow", "#4A1A70", "STEAL"),
    "grotte_amethyste": ("greatvibes", "#C080F0", "plain", None, "TAP"),
    "grotte_envouteur": ("griffy", "#9A50E0", "outline", "#20082A", "TAPRATE"),
    "grotte_catacombe": ("imfellenglishsc", "#C8B89A", "shadow", None, "DEF"),
    "grotte_necromant": ("unifrakturmaguntia", "#6AE06A", "glow", "#6A2A9A", "STEAL"),
    "grotte_goule": ("creepster", "#C04040", "outline", "#2A6A2A", "ATK"),
    "grotte_croise": ("medievalsharp", "#E04040", "plain", None, "HP"),
    "grotte_lion_argent": ("cinzel", "#D8E0EA", "outline", "#2A4A9A", "DEF"),
    "grotte_templier": ("grenzegotisch", "#E8C050", "outline", "#1A3A8A", "HP"),
    "grotte_aigle_bleu": ("modernantiqua", "#5AB0D0", "plain", None, "SPD"),
    "grotte_griffon": ("federant", "#6AB07A", "shadow", None, "ATK"),
    "grotte_bouc_noir": ("newrocker", "#9A8A7A", "shadow", None, "CDMG"),
    "grotte_profondeurs": ("orbitron", "#3AD0C0", "glow", "#0A4A50", "ORE"),
    "grotte_filon": ("pirataone", "#40D0C0", "grad", "#C0F0F0", "GOLD"),
    "grotte_ombre_ailee": ("jimnightshade", "#E04050", "glow", "#300010", "ATK"),
    "grotte_traqueur": ("sancreek", "#8AB070", "shadow", None, "CRIT"),
    "grotte_obsidienne": ("metalmania", "#8A8A9A", "outline", "#000000", "CDMG"),
    "grotte_contrebandier": ("caveat", "#C0A070", "plain", None, "GOLD"),
    "grotte_lac_gele": ("kalam", "#B8E8F8", "glow", "#4A9AD0", "SPD"),
    "grotte_alchimiste": ("imfellenglish", "#70E0A0", "grad", "#D070E0", "FIND"),
    # ── Désert : les ordinaires
    "desert_simoun": ("aladin", "#E0C080", "grad", "#80C0F0", "SPD"),
    "desert_mirage": ("greatvibes", "#9AD0F0", "glow", "#4A8AD0", "CRIT"),
    "desert_oasis": ("macondo", "#40D0C0", "plain", None, "HP"),
    "desert_voie_lactee": ("audiowide", "#C080F0", "glow", "#3A50C0", "FIND"),
    "desert_vizir": ("aladin", "#50C070", "outline", "#5A3A0A", "GOLD"),
    "desert_cobra": ("berkshireswash", "#30C070", "outline", "#0A3A1A", "CDMG"),
    "desert_assassin": ("pirataone", "#A050D0", "shadow", None, "CRIT"),
    "desert_momie": ("eater", "#D8CCA8", "plain", None, "STEAL"),
    "desert_roi_dunes": ("cinzeldecorative", "#E8C050", "outline", "#1A3A8A", "DEF"),
    "desert_automate": ("orbitron", "#D09040", "plain", None, "TAPRATE"),
    "desert_nomade": ("kalam", "#C0A880", "plain", None, "ORE"),
    "desert_chamelier": ("rye", "#C8B090", "plain", None, "TAP"),
    "desert_source": ("hennypenny", "#50C8F0", "glow", "#2A70C0", "STEAL"),
    "desert_legionnaire": ("cinzel", "#D04A3A", "plain", None, "DEF"),
    "desert_paladin": ("medievalsharp", "#E8C050", "grad", "#5A8AE0", "HP"),
    "desert_hospitalier": ("imfellenglishsc", "#F0F0F0", "outline", "#C02020", "DEF"),
    # ── Désert : dieux et légendes
    "desert_seth": ("newrocker", "#6A8AE0", "glow", "#1A3AA0", "slow", ["bolt:NAVY", "puff:TAN"]),
    "desert_horus": ("cinzeldecorative", "#E8C050", "grad", "#3A6AE0", "hit", ["slash:GOLD", "twinkle:NAVY"]),
    "desert_ra": ("cinzel", "#F8D040", "glow", "#E07010", "heavy", ["blast:GOLD", "firework:AMBER"]),
    "desert_archange": ("greatvibes", "#F8F0D0", "glow", "#E8C050", "heal", ["heal:GOLD", "twinkle:GOLD"]),
    "desert_cesar": ("cinzel", "#D03A3A", "outline", "#E8C050", "fast", ["slash:RED"]),
    "desert_hannibal": ("federant", "#D04A3A", "grad", "#E8C050", "slow", ["impact:COPPER", "puff:TAN"]),
    "desert_spartacus": ("grenzegotisch", "#9A9AA8", "shadow", None, "drain", ["slash:STEEL", "splatter:BLOOD"]),
    "desert_sirius": ("spectralsc", "#F0F8FF", "glow", "#8AC8F0", "hit", ["bolt:ICE", "twinkle:ICE"]),
    "desert_canopus": ("modernantiqua", "#9AD0F8", "glow", "#3A7AD0", "ward", ["ripple:ICE", "bubbles:ICE:SHARD"]),
    "desert_thot": ("fondamento", "#C8D0F8", "grad", "#8A70E0", "hit", ["sigil:ARCANE"]),
    "desert_cleopatre": ("greatvibes", "#C040C0", "grad", "#E8C050", "drain", ["poison:VIOLET", "twinkle:GOLD"]),
    "desert_sobek": ("pirataone", "#50B060", "grad", "#E8C050", "slow", ["wave:TEAL", "splatter:JADE"]),
    "desert_alexandre": ("spectralsc", "#E8C050", "shadow", None, "heavy", ["crit:GOLD", "slash:GOLD"]),
    "desert_ramses": ("aladin", "#E8C050", "outline", "#1A3A8A", "ward", ["sigil:GOLD"]),
    # ── Glace : dieux et légendes
    "glace_odin": ("unifrakturmaguntia", "#E8C050", "outline", "#1A2A5A", "slow", ["nova:NAVY", "twinkle:GOLD"]),
    "glace_thor": ("metalmania", "#8AB8F0", "glow", "#1A50D0", "hit", ["bolt:ZAP", "impact:ZAP"]),
    "glace_valkyrie": ("cinzeldecorative", "#E8ECF8", "grad", "#E8C050", "ward", ["spiral:SILVER"]),
    "glace_freyja": ("greatvibes", "#E070C0", "grad", "#E8C050", "heal", ["heal:ROSE", "twinkle:GOLD"]),
    "glace_saturne": ("audiowide", "#B080E0", "glow", "#4A2A8A", "slow", ["vortex:ARCANE"]),
    "glace_polaris": ("spectralsc", "#E8D070", "glow", "#2A4AA0", "fast", ["bubbles:GOLD:STAR"]),
    "glace_baldr": ("cinzel", "#FFF0B0", "glow", "#E8B030", "heal", ["heal:AMBER", "firework:GOLD"]),
    "glace_heimdall": ("macondo", "#E8C050", "grad", "#6AC0F0", "hit", ["wave:RAINBOW"]),
    "glace_achille": ("federant", "#D0A050", "outline", "#A02020", "fast", ["slash:COPPER"]),
    "glace_charlemagne": ("unifrakturmaguntia", "#D8DCE4", "outline", "#101010", "ward", ["sigil:STEEL"]),
    "glace_jeanne": ("almendra", "#E8ECF4", "grad", "#4A7AE0", "heal", ["heal:SILVER", "twinkle:NAVY"]),
    "glace_roland": ("medievalsharp", "#D8DCE4", "grad", "#4A7AE0", "heavy", ["slash:SILVER", "impact:GOLD"]),
    "glace_amaterasu": ("fondamento", "#F8C030", "glow", "#E05010", "hit", ["blast:GOLD"]),
    "glace_susanoo": ("newrocker", "#E04040", "outline", "#101010", "slow", ["bolt:SHADOW", "wave:NAVY"]),
    "glace_fafnir": ("metalmania", "#E04030", "glow", "#801000", "slow", ["blast:HOT", "puff:SMOKE"]),
    "glace_nidhogg": ("pirataone", "#8A8A9A", "outline", "#000000", "drain", ["splatter:SHADOW", "bones:BONE"]),
    "glace_jormungand": ("berkshireswash", "#50C070", "grad", "#E8C050", "fast", ["poison:JADE"]),
    "glace_surtr": ("germaniaone", "#F07020", "glow", "#A01000", "heavy", ["meteor:HOT"]),
    "glace_muspelheim": ("eater", "#F8A030", "grad", "#E02010", "hit", ["wisp:FIRE", "firework:HOT"]),
    "glace_loki": ("jimnightshade", "#50D070", "grad", "#E8C050", "slow", ["confetti:RAINBOW", "puff:JADE"]),
    "glace_hel": ("creepster", "#A060D0", "glow", "#300040", "drain", ["skulls:VIOLET", "puff:SHADOW"]),
    "glace_jupiter": ("grenzegotisch", "#F0D060", "glow", "#3A60D0", "heavy", ["bolt:GOLD", "impact:ZAP"]),
    "glace_coeur_lion": ("cinzeldecorative", "#E8C050", "outline", "#A01010", "hit", ["crit:GOLD"]),
    "glace_mars": ("sancreek", "#E04A30", "shadow", None, "fast", ["impact:RED"]),
    "glace_hadrien": ("cinzel", "#C04030", "grad", "#E8C050", "ward", ["sigil:COPPER"]),
    "glace_yggdrasil": ("uncialantiqua", "#60C060", "grad", "#E8C050", "heal", ["heal:GREEN", "bubbles:GREEN:LEAF"]),
    # ── Volcan : dieux et légendes
    "volcan_vulcain": ("germaniaone", "#F08030", "grad", "#A03010", "slow", ["impact:HOT", "puff:SMOKE"]),
    "volcan_hephaistos": ("unifrakturmaguntia", "#F06020", "glow", "#401000", "ward", ["sigil:FIRE"]),
    "volcan_promethee": ("fondamento", "#F8A040", "glow", "#E04010", "hit", ["wave:FIRE"]),
    "volcan_phenix": ("greatvibes", "#F8C040", "grad", "#F04020", "heal", ["spiral:GOLD", "wisp:HOT"]),
    "volcan_puissance": ("metalmania", "#F89030", "glow", "#C04000", "heavy", ["blast:FIRE", "crit:AMBER"]),
    "volcan_zeus": ("cinzeldecorative", "#F8E060", "glow", "#3A70E0", "slow", ["bolt:GOLD", "twinkle:GOLD"]),
    "volcan_poseidon": ("macondo", "#40C0D0", "grad", "#1A5AB0", "slow", ["wave:ICE", "bubbles:NAVY"]),
    "volcan_atlantide": ("audiowide", "#40E0D0", "glow", "#0A6A70", "ward", ["bubbles:TEAL", "ripple:TEAL"]),
    "volcan_eternite": ("spectralsc", "#D0F0FF", "glow", "#5AA8E0", "hit", ["bubbles:ICE:SHARD", "ripple:ICE"]),
    "volcan_chronos": ("orbitron", "#D0E0F8", "glow", "#8A70E0", "fast", ["spiral:SILVER"]),
    "volcan_iris": ("hennypenny", "#F0E0F8", "grad", "#80D0F0", "hit", ["firework:RAINBOW"]),
    "volcan_aphrodite": ("greatvibes", "#F070A0", "grad", "#F0C0D0", "drain", ["bubbles:ROSE:HEART", "splatter:ROSE"]),
    "volcan_andromede": ("almendra", "#F090D0", "glow", "#E8C050", "hit", ["twinkle:ROSE", "nova:ROSE"]),
    "volcan_infini": ("cinzeldecorative", "#C090F0", "grad", "#5A70E0", "slow", ["nova:VOID", "twinkle:NEON"]),
    "volcan_orion": ("grenzegotisch", "#A070E0", "glow", "#3A1A70", "fast", ["slash:VIOLET", "twinkle:VIOLET"]),
    "volcan_hades": ("unifrakturmaguntia", "#60E070", "glow", "#301040", "drain", ["skulls:JADE", "wisp:JADE"]),
    "volcan_cerbere": ("newrocker", "#E05030", "outline", "#200808", "fast", ["splatter:BLOOD"]),
    "volcan_anubis": ("cinzel", "#E8C050", "outline", "#101010", "hit", ["sigil:GOLD", "puff:SHADOW"]),
    "volcan_tiamat": ("pirataone", "#D06040", "grad", "#E8C050", "slow", ["blast:COPPER", "splatter:RED"]),
    "volcan_roi_dragon": ("metalmania", "#B070D0", "grad", "#E8C050", "heavy", ["blast:VOID", "crit:GOLD"]),
    "volcan_typhon": ("jimnightshade", "#9A9AA8", "glow", "#D02020", "slow", ["vortex:SLATE", "bolt:RED"]),
    "volcan_apocalypse": ("creepster", "#C02040", "glow", "#400010", "heavy", ["meteor:SHADOW", "skulls:BLOOD"]),
    "volcan_leonidas": ("federant", "#E8C050", "outline", "#A01010", "ward", ["ripple:COPPER", "impact:GOLD"]),
    "volcan_neant": ("metamorphous", "#A050E0", "glow", "#200030", "slow", ["vortex:VOID"]),
    "volcan_trou_noir": ("orbitron", "#C080F0", "glow", "#6A20A0", "heavy", ["vortex:INK", "nova:VOID"]),
    "volcan_nebuleuse": ("macondo", "#D0A0F0", "glow", "#8040C0", "hit", ["puff:ARCANE", "twinkle:NEON"]),
    "volcan_camazotz": ("sancreek", "#9A50D0", "shadow", None, "drain", ["splatter:NEON", "wisp:VIOLET"]),
    "volcan_basilic": ("eater", "#A0E040", "glow", "#E04010", "slow", ["beam:HOT"]),
    "volcan_cyclope": ("rye", "#E04030", "outline", "#101010", "heavy", ["beam:RED", "blast:RED"]),
    "volcan_attila": ("germaniaone", "#A8A8B4", "outline", "#300000", "fast", ["slash:STEEL"]),
    "volcan_gengis": ("aladin", "#D08040", "grad", "#F04010", "hit", ["slash:FIRE"]),
    "volcan_goliath": ("metalmania", "#A0A0B0", "shadow", None, "heavy", ["impact:STEEL", "puff:TAN"]),
    "volcan_hecate": ("griffy", "#70E050", "glow", "#4A108A", "slow", ["poison:JADE", "sigil:VIOLET"]),
}

ENGINE_KT = '''package com.Atom2Universe.app.crypto.rpg.engine

/**
 * Les sets d'équipement : écrit par tools/rpg/ecrire_sets.py, ne pas retoucher à la main (la table est dans le script).
 *
 * Un seul palier par set (28/11/2026, sa demande) : [RpgSet.need] pièces du même set portées ensemble. Un set ordinaire
 * donne alors un petit bonus de stat ([RpgSet.affix], de la valeur [value]) ; le set d'un dieu ou d'une légende,
 * qui en demande trois, lance un sort à lui ([RpgSet.spell]) toutes les [RpgSet.every] secondes.
 */
enum class RpgSpell {
    /** Dégâts : [RpgSet.share] de l'attaque. */
    HIT,
    /** Dégâts ([RpgSet.share] de l'attaque), et la moitié rendue en vie. */
    DRAIN,
    /** Vie rendue : [RpgSet.share] de la vie. */
    HEAL,
    /** Un bouclier de [RpgSet.share] de la vie, qui encaisse avant elle (il ne s'empile pas). */
    WARD,
}

/** [size] : combien de pièces a le set en tout ; [need] : combien il en faut portées pour son bonus. */
class RpgSet(val key: String, val need: Int, val size: Int, val affix: RpgAffix?, val spell: RpgSpell?, val share: Double, val every: Float)

object RpgSets {
    /** Ce que la part de vie rendue d'un sort [RpgSpell.DRAIN] est de ses dégâts. */
    const val DRAIN_HEAL = 0.5

    /**
     * Le bonus d'un set ordinaire, en points de pourcentage (en touchers par seconde pour [RpgAffix.TAP_RATE]) : à peu
     * près une ligne de bonus au haut de sa fourchette.
     */
    fun value(affix: RpgAffix): Double = when (affix) {
        RpgAffix.ATTACK, RpgAffix.HEALTH -> 6.0
        RpgAffix.DEFENSE, RpgAffix.FIND -> 10.0
        RpgAffix.SPEED, RpgAffix.CRIT -> 5.0
        RpgAffix.CRIT_DAMAGE, RpgAffix.TAP -> 30.0
        RpgAffix.LIFESTEAL -> 1.5
        RpgAffix.GOLD -> 15.0
        RpgAffix.ORE -> 12.0
        RpgAffix.TAP_RATE -> 1.0
        else -> 0.0
    }

    val ALL = arrayOf(
%s
    )
}
'''

UI_KT = '''package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.R
import com.Atom2Universe.app.games.pixel.PxRamps
import com.Atom2Universe.app.games.pixel.PxVfx

/**
 * Les sets vus de l'écran : écrit par tools/rpg/ecrire_sets.py, ne pas retoucher à la main.
 *
 * [OF] : le set de chaque dessin de pièce (rang dans RpgSets.ALL, -1 : aucun), un tableau par emplacement (rang dans
 * RpgSlot), dans l'ordre de [RpgArt.designIndex]. [FONTS], [INK], [EFFECT], [INK2] : l'écriture de chaque set (police,
 * couleur, effet, seconde couleur). [FX] : les effets de son sort (effet, rampe, forme), par groupes de trois.
 */
internal object RpgSetLooks {
    const val PLAIN = 0; const val GLOW = 1; const val OUTLINE = 2; const val SHADOW = 3; const val GRAD = 4

    %s

    val OF = arrayOf(
%s
    )
    val FONTS = intArrayOf(
%s
    )
    val INK = intArrayOf(
%s
    )
    val EFFECT = intArrayOf(%s)
    val INK2 = intArrayOf(
%s
    )
    /** Les effets du sort de chaque set : des groupes (effet, rampe, forme) ; vide pour un set sans sort. */
    val FX: Array<Array<Any>> = arrayOf(
%s
    )
}
'''


def color(h):
    return "0xFF" + h[1:].upper() + ".toInt()"


def ramp(name):
    if name in VFX_RAMPS:
        return "PxVfx." + name
    if name in PX_RAMPS:
        return "PxRamps." + name
    raise SystemExit("rampe inconnue : " + name)


def main():
    folder = sys.argv[1]
    sys.path.insert(0, os.path.join(folder, "outils"))
    from ensembles import ENSEMBLES  # noqa: E402
    WORLD = ["prairie", "foret", "grotte", "desert", "glace", "volcan"]
    names = {}
    for world, key, fr, en, _, _ in ENSEMBLES:
        k = "%s_%s" % (WORLD[world], key)
        names[k] = (re.sub(r"\[([^\]]+)\]", lambda m: m.group(1).split("|")[0], fr).replace("{n}", "Set"), en.replace("{n}", "Set"))
    keys = list(STYLES)
    if set(keys) != set(names):
        raise SystemExit("sans style : %s\nsans set : %s" % (sorted(set(names) - set(keys)), sorted(set(keys) - set(names))))
    index = {k: i for i, k in enumerate(keys)}

    with open(PACK, encoding="utf-8") as f:
        pack = set(re.findall(r"^@(item_\w+)", f.read(), re.M))
    with open(os.path.join(folder, "noms.csv"), encoding="utf-8-sig", newline="") as f:
        of_design = {r["dessin"]: r["ensemble"] for r in csv.DictReader(f, delimiter=";")}
    count = {k: 0 for k in keys}
    of_lines = []
    for pieces in SLOTS:
        order = designs(pack, pieces)
        row = []
        for d in order:
            k = of_design.get(d, "")
            row.append(index[k] if k else -1)
            if k:
                count[k] += 1
        of_lines.append("        intArrayOf(%s)," % ", ".join(map(str, row)))

    sets, fonts, inks, effects, inks2, fxs, used = [], [], [], [], [], [], set()
    for k in keys:
        st = STYLES[k]
        font, ink, effect, ink2, bonus = st[:5]
        if effect not in EFFECTS:
            raise SystemExit("%s : effet %s" % (k, effect))
        if effect != "plain" and effect != "shadow" and not ink2:
            raise SystemExit("%s : seconde couleur manquante" % k)
        used.add(font)
        fonts.append("        R.font.rpg_set_%s," % font)
        inks.append("        %s," % color(ink))
        effects.append(str(EFFECTS.index(effect)))
        inks2.append("        %s," % (color(ink2) if ink2 else "0"))
        if bonus in STATS:
            need = 2
            sets.append('        RpgSet("%s", %d, %d, RpgAffix.%s, null, 0.0, 0f),' % (k, need, count[k], STATS[bonus]))
            fxs.append("        arrayOf(),")
        else:
            kind, share, every = SPELLS[bonus]
            need = 3
            sets.append('        RpgSet("%s", %d, %d, null, RpgSpell.%s, %s, %sf),' % (k, need, count[k], kind, share, every))
            parts = []
            for spec in st[5]:
                bits = spec.split(":")
                if bits[0] not in FX:
                    raise SystemExit("%s : effet de sort %s" % (k, bits[0]))
                shape = bits[2] if len(bits) > 2 else "CIRCLE"
                if shape not in SHAPES:
                    raise SystemExit("%s : forme %s" % (k, shape))
                parts.append('"%s", %s, PxVfx.%s' % (bits[0], ramp(bits[1]), shape))
            fxs.append("        arrayOf(%s)," % ", ".join(parts))
        if count[k] < need:
            raise SystemExit("%s : %d pièces, il en faut %d" % (k, count[k], need))

    for font in sorted(used):
        if not os.path.exists(os.path.join(FONTS, "rpg_set_%s.ttf" % font)):
            raise SystemExit("police absente : res/font/rpg_set_%s.ttf" % font)

    with open(os.path.join(KT, "engine", "RpgSets.kt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(ENGINE_KT % "\n".join(sets))
    fx_names = "val FX_KINDS = arrayOf(%s)" % ", ".join('"%s"' % x for x in FX)
    with open(os.path.join(KT, "ui", "RpgSetLooks.kt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(UI_KT % (fx_names, "\n".join(of_lines), "\n".join(fonts), "\n".join(inks), ", ".join(effects), "\n".join(inks2), "\n".join(fxs)))
    for lang, column, folder_name in (("en", 1, "values"), ("fr", 0, "values-fr")):
        lines = ['<?xml version="1.0" encoding="utf-8"?>',
                 "<!-- Les noms des sets de l'Aventure, dans l'ordre de RpgSets.ALL : écrit par tools/rpg/ecrire_sets.py, ne pas retoucher à la main. -->",
                 "<resources>", '    <string-array name="rpg_set_names">']
        lines += ["        <item>%s</item>" % android(names[k][column]) for k in keys]
        lines += ["    </string-array>", "</resources>", ""]
        with open(os.path.join(MAIN, "res", folder_name, "strings_rpg_sets.xml"), "w", encoding="utf-8", newline="\n") as f:
            f.write("\n".join(lines))
    legend = sum(1 for k in keys if STYLES[k][4] not in STATS)
    print("ok : %d sets (%d à sort), %d polices" % (len(keys), legend, len(used)))
    unused = sorted(f for f in os.listdir(FONTS) if f.startswith("rpg_set_") and f[8:-4] not in used)
    if unused:
        print("polices inutilisées :", unused)


if __name__ == "__main__":
    main()
