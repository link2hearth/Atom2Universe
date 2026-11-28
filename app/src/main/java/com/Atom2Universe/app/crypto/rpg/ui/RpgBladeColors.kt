package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.games.pixel.PxColor
import com.Atom2Universe.app.games.pixel.PxVfx

/**
 * La couleur de l'effet et des chiffres de chaque arme (28/11/2026, sa demande), une par dessin, dans l'ordre des
 * dessins d'armes ([RpgArt] : modèle puis numéro). Choisie à l'œil sur son icône : la teinte de la lame quand elle en a
 * une ; pour une lame blanche, d'acier ou d'os, une teinte terne ou pastel tirée de son nom (le but : le plus de
 * couleurs différentes possible). [DARK] : la même teinte, mais sombre (la Lame du corbeau) ; [BLACK] : du noir (la
 * Lame des brumes).
 */
internal object RpgBladeColors {
    private const val DARK = 0x01000000
    private const val BLACK = 0x01000000

    private val COLORS = intArrayOf(
        // 0 à 21 : aventurier, rosée, ronce, printemps, haies, lion rouge, forgeron, couleuvre, bricoleur, herboriste,
        // trappeur, rôdeur, apiculteur, mare, champion, chaman, arène, voyageur, berger, braconnier, mare, automne.
        0xC08040, 0x60C850, 0x4E9A3A, 0x50C890, 0x8AA040, 0xE07830, 0xD08848, 0xA8C030, 0xD89040, 0x40D060,
        0xB86030, 0x5A8A3A, 0xC8A040, 0x9AE040, 0xE09030, 0x78A858, 0xD06830, 0x6A9A4A, 0x70B060, 0xA8F040,
        0x60E040, 0xE88A30,
        // 22 à 49 : preux, belladone, loup, runique, croquemitaine, lune, vampire, maraudeur, brumes, sorcière,
        // maléfice, araignée, ossuaire, belladone, drakkar, nuit, bûcheron, chevalier noir, sabre de la lune, corbeau,
        // filon, nécromant, gouffre, turquoise, mineur, goule, devin, catacombe.
        0xE8A0A0, 0xB040C0, 0x5A4A80, 0x60C8C8, 0x7A40A0, 0x3050B0, 0xC02040, 0xA04040, BLACK, 0xE050D0,
        0x8040C0, 0x6A3A8A, 0x70D090, 0x9050F0, 0x7098B0, 0x5048C0, 0xA87850, BLACK, 0x2A70C8, DARK or 0x5A3A80,
        0x40B8E0, 0xE0D0A8, 0x6040A0, 0x40D0B0, 0xB89060, 0xC04848, 0x7040D0, 0x98A880,
        // 50 à 76 : lion d'argent, aigle bleu, flocon, lac gelé, lac gelé, écho, abysses, spectre, profondeurs,
        // astrologue, griffon, cristal, quartz, lune noire, simoun, Canopus, momie, Sobek, automate, Thot, César,
        // mirage, Sirius, assassine, vizir, djinn, oasis.
        0xB8A8E8, 0x3A90E8, 0xC0E8FF, 0x80D8F0, 0xA0E8F8, 0x70E8D8, 0x30B0A0, 0xB0F0D8, 0x4AA0B0, 0xD8C8F0,
        0x8AB878, 0xB0E0FF, 0xF0B8D0, 0x90A8F0, 0x4090F0, 0x70C0F0, 0xD8C090, 0x6A9A60, 0xC8A050, 0x4058E0,
        0x9050A0, 0xF0C8A0, 0xA8F0FF, DARK or 0x405080, 0x90C0B0, 0x70D8B8, 0x30A0F0,
        // 77 à 100 : Horus, Alexandre, Râ, paladin, Seth, archange, éclair d'or, Baal, Odin, Achille, Charlemagne,
        // Roland, Perun, Borée, Jörmungand, Susanoo, Baldr, valkyrie, Heimdall, Thor, Jeanne d'Arc, Jupiter, Polaris,
        // Amaterasu.
        0x5080E0, 0xF0C040, 0xF8A820, 0xF0D878, 0xF0E040, 0xF8E8B0, 0xE8C030, 0xD8F040, 0x3060C0, 0xF0B030,
        0xE8D8A0, 0xB0C8E8, 0xF0C828, 0x60E0F0, 0x40C070, 0x7090C0, 0xF8D040, 0xC0B0F0, 0xF0A830, 0x80C8FF,
        0xD86070, 0x30C8F0, 0x90B8FF, 0xF09848,
        // 101 à 127 : Tyr, Muspelheim, Loki, Freyja, Surtr, Néant, infini, Orion, nébuleuse, Hadès, Aphrodite, Tiamat,
        // phénix, Vulcain, Prométhée, Gengis Khan, puissance, basilic, roi dragon, Iris, Léonidas, Héphaïstos, Goliath,
        // trou noir, Andromède, Attila, Apocalypse.
        0xD03028, 0xF05020, 0xF8A020, 0xE070E8, 0xC84018, DARK or 0x6030A0, 0x6040C0, 0x9040C0, 0xC090F0,
        DARK or 0x902030, 0xF078C0, 0xA02020, 0xF07020, 0xE04820, 0xF89030, 0xF06830, 0xF04020, 0xE8B848,
        0x802838, 0xE040B0, 0xC02838, 0xE87828, 0xF05828, DARK or 0x5030A0, 0xF090B0, DARK or 0x801818, 0xB82820,
    )

    /** Le noir de la Lame des brumes : du presque noir au gris de fumée. */
    private val INK = intArrayOf(0xFF07070B.toInt(), 0xFF101016.toInt(), 0xFF1A1A22.toInt(), 0xFF262632.toInt(),
        0xFF363646.toInt(), 0xFF4C4C60.toInt())

    private val darks = HashMap<Int, IntArray>()

    /** Les six tons (du sombre au clair) de l'arme au dessin [index] ; null pour un dessin hors de la table. */
    fun ramp(index: Int): IntArray? {
        val c = COLORS.getOrNull(index) ?: return null
        if (c == BLACK) return INK
        if (c and DARK != 0) return darks.getOrPut(c) {
            var sat = 0f
            PxColor.hsv(c or (0xFF shl 24)) { sat = it[1] }
            val values = floatArrayOf(.07f, .13f, .2f, .3f, .42f, .56f)
            IntArray(6) { k -> PxColor.hsv(c or (0xFF shl 24)) { it[1] = sat; it[2] = values[k] } }
        }
        return PxVfx.tint(c or (0xFF shl 24))
    }
}
