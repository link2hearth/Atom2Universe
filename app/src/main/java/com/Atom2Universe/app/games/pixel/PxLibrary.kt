package com.Atom2Universe.app.games.pixel

import android.content.res.AssetManager

/**
 * La bibliothèque de dessins commune à tous les jeux en pixel art : tout ce qui est rangé sous `assets/pixel/`.
 *
 *     val explosions = PxLibrary.effects(assets, PxEffects.EXPLOSIONS)
 *     val boom = explosions.anim("epic_explosion_001")
 *     boom.put(screen, boom.once(k), x, y)        // k de 0 à 1 ; (x, y) est le centre de l'effet
 *
 * Un fichier n'est lu qu'à la demande, et rien n'y est décodé avant d'être dessiné (voir [PxPack]) : un jeu garde
 * les fichiers dont il se sert, le temps de sa partie.
 *
 * Le rangement, par genre et non par jeu :
 * - `effets/` : les familles de [PxEffects], `legacy` (explosions, coups, tirs), `auras` (Aventure) ;
 * - `personnages/` : héros et monstres (`legacy_gothique`, `legacy_scifi`, `legacy_rpg`, `legacy_mignons`, `zombies`,
 *   `academie`, `chevalier`, `guerriere` : un personnage de plateforme complet, avec ses zones…), et ceux de Survivor
 *   et du Donjon ;
 * - `vaisseaux/`, `objets/`, `decors/`, `interface/`, `polices/`.
 *
 * Un dessin n'y est qu'une fois, dans une seule couleur : ses variantes se font ici, en repeignant sa palette
 * ([PxPack.anim] avec une repeinte ; [PxColor.hsv] pour tout le dessin, [PxColor.only] pour une seule matière).
 * `tools/pixel/doublons.py` signale les dessins de même forme.
 *
 * `tools/pixel/planches.py` refait les planches d'aperçu (chaque dessin sous son nom) et le catalogue de tous les
 * fichiers ; `tools/pixel/convertir_gigapack.py` et `convertir_legacy.py` refont les fichiers tirés des deux packs.
 */
object PxLibrary {
    const val ROOT = "pixel"

    /** Une famille d'effets : explosions, impacts, sorts… */
    fun effects(assets: AssetManager, family: PxEffects): PxPack = pack(assets, "effets/${family.file}")

    /**
     * La planche `assets/pixel/<path>.txt`. Plusieurs chemins se lisent comme une seule planche : un personnage et ses
     * zones, à repeindre par [PxPack.zoned] :
     *
     *     val warrior = PxLibrary.pack(assets, "personnages/guerriere", "personnages/guerriere_zones")
     *     val idle = warrior.zoned("warrior_idle", "bleue") { zone, c -> if (zone == 7) PxColor.hsv(c) { it[0] = .62f } else c }
     */
    fun pack(assets: AssetManager, vararg paths: String): PxPack {
        // Lu en octets (un par lettre), sans passer par un texte Java qui en prendrait deux.
        val parts = paths.map { path -> assets.open("$ROOT/$path.txt").use { it.readBytes() } }
        if (parts.size == 1) return PxPack(parts[0])
        val out = java.io.ByteArrayOutputStream(parts.sumOf { it.size + 1 })
        parts.forEachIndexed { i, b -> if (i > 0) out.write('\n'.code); out.write(b) }
        return PxPack(out.toByteArray())
    }
}

/**
 * Les familles d'effets de `assets/pixel/effets/`, tirées du « Super Pixel Effects Gigapack » (Will Tice / unTied
 * Games, cité dans À propos). L'ancrage de chaque dessin est le centre de l'effet.
 */
enum class PxEffects(val file: String) {
    /** epic_explosion_001-002, stylized_explosion_001-003, symmetrical_explosion_001, 002, 004. */
    EXPLOSIONS("explosions"),
    /** directional_impact_001-004, symmetrical_impact_001-004 et 006, toon_impact_002. */
    IMPACTS("impacts"),
    /** fire_looping_003B et 004B : des feux en boucle (les deux autres sont dans `effets/auras`, à repeindre). */
    FIRE("feu"),
    /** lightning_burst_001-003, lightning_strike_001 (l'arc en boucle est dans `effets/auras`). */
    LIGHTNING("eclairs"),
    /** directional_, looping_ (001-002), stylized_skull_ et symmetrical_smoke_burst_001. */
    SMOKE("fumee"),
    /** burst_splatter_001 et 003, directional_splatter_001, 003, 006. */
    SPLATTERS("eclaboussures"),
    /** spell_absorb, attack_up, death (001-002), defense_up, haste, heal, poison ; status_confused, poison, sparkling. */
    SPELLS("sorts"),
    /** Gerbes de bulles, de pièces, de notes, de cœurs, d'étincelles, feux d'artifice, éclat de lumière. */
    MAGIC_BURSTS("eclats_magiques"),
    /** scifi_charge_up, heartbeat (fast, slow, flatline), muzzle_flash (001, 003), spark_burst, warp (001-003). */
    SCIFI("scifi"),
    /** symbol_alert, question, lightbulb, crown, success, failure, warning, pouces, rangs A à F et S, bonus d'attaque, de défense, de magie. */
    SYMBOLS("symboles"),
}
