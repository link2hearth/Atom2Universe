package com.Atom2Universe.app.games.pixel

import com.Atom2Universe.app.util.SecureAssets
import android.content.res.AssetManager

/**
 * La bibliothèque de dessins commune à tous les jeux en pixel art : tout ce qui est rangé sous `assets/pixel/`.
 *
 *     val effets = PxLibrary.pack(assets, "effets/legacy")
 *     val boom = effets.anim(nom)
 *     boom.put(screen, boom.once(k), x, y)        // k de 0 à 1 ; (x, y) est le centre de l'effet
 *
 * Un fichier n'est lu qu'à la demande, et rien n'y est décodé avant d'être dessiné (voir [PxPack]) : un jeu garde
 * les fichiers dont il se sert, le temps de sa partie.
 *
 * Le rangement, par genre et non par jeu :
 * - `effets/` : `legacy` (explosions, coups, tirs), `foozle_effets`, `auras` (la flamme des coffres de l'Aventure) ;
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
 * fichiers ; `tools/pixel/convertir_legacy.py` refait les fichiers tirés du pack Legacy.
 */
object PxLibrary {
    const val ROOT = "pixel"

    /**
     * Vrai si les dessins sont là, lisibles. Ils sont chiffrés sur GitHub (git-crypt) : une copie du dépôt sans la
     * clé n'a à leur place que des fichiers qui commencent par `\0GITCRYPT\0`, ou plus de fichiers du tout. Les jeux
     * en pixel et l'Aventure du clicker disparaissent alors de l'appli au lieu de planter.
     */
    val present: Boolean by lazy {
        com.Atom2Universe.app.util.SecureAssets.readable(com.Atom2Universe.app.A2UApplication.appContext.assets, PxFont.ASSET)
    }

    /**
     * La planche `assets/pixel/<path>.txt`. Plusieurs chemins se lisent comme une seule planche : un personnage et ses
     * zones, à repeindre par [PxPack.zoned] :
     *
     *     val warrior = PxLibrary.pack(assets, "personnages/guerriere", "personnages/guerriere_zones")
     *     val idle = warrior.zoned("warrior_idle", "bleue") { zone, c -> if (zone == 7) PxColor.hsv(c) { it[0] = .62f } else c }
     */
    fun pack(assets: AssetManager, vararg paths: String): PxPack {
        // Lu en octets (un par lettre), sans passer par un texte Java qui en prendrait deux.
        val parts = paths.map { path -> SecureAssets.bytes(assets, "$ROOT/$path.txt") }
        if (parts.size == 1) return PxPack(parts[0])
        val out = java.io.ByteArrayOutputStream(parts.sumOf { it.size + 1 })
        parts.forEachIndexed { i, b -> if (i > 0) out.write('\n'.code); out.write(b) }
        return PxPack(out.toByteArray())
    }
}
