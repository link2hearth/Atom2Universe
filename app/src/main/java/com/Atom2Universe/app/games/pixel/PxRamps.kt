package com.Atom2Universe.app.games.pixel

/**
 * Des palettes toutes prêtes pour habiller héros et ennemis : des rampes de couleurs, du plus sombre au plus clair,
 * tirées de deux palettes de Lospec faites pour que toutes leurs couleurs se marient :
 * - « Apollo » d'AdamCYounis (46 couleurs, en rampes de six) : https://lospec.com/palette-list/apollo
 * - « Resurrect 64 » de Kerrie Lake (64 couleurs) : https://lospec.com/palette-list/resurrect-64
 *
 * Une rampe repeint une matière d'un dessin (armure, tissu, lame…) : chaque ton de la matière dans le dessin prend un
 * ton de la rampe ([PxMaterial]). Avec les zones d'un personnage ([PxPack.zoned] ou son dessin `_zones`), on lui
 * change de tenue sans perdre ses ombres ni sa lumière, et avec des couleurs qui vont ensemble.
 */
object PxRamps {
    // ── Apollo ──
    /** Bleu nuit à bleu glacier. */
    val NAVY = ramp(0x172038, 0x253a5e, 0x3c5e8b, 0x4f8fba, 0x73bed3, 0xa4dddb)
    /** Vert forêt à vert tendre. */
    val GREEN = ramp(0x19332d, 0x25562e, 0x468232, 0x75a743, 0xa8ca58, 0xd0da91)
    /** Brun chaud à crème : cuir, bois, peau. */
    val TAN = ramp(0x4d2b32, 0x7a4841, 0xad7757, 0xc09473, 0xd7b594, 0xe7d5b3)
    /** Brun rouge à or : bronze, or, cheveux roux à blonds. */
    val AMBER = ramp(0x341c27, 0x602c2c, 0x884b2b, 0xbe772b, 0xde9e41, 0xe8c170)
    /** Lie-de-vin à orange : tissus rouges, sang. */
    val RED = ramp(0x241527, 0x411d31, 0x752438, 0xa53030, 0xcf573c, 0xda863e)
    /** Violet sombre à rose. */
    val VIOLET = ramp(0x1e1d39, 0x402751, 0x7a367b, 0xa23e8c, 0xc65197, 0xdf84a5)
    /** Presque noir à gris d'ardoise : fer sombre, tissus noirs. */
    val INK = ramp(0x090a14, 0x10141f, 0x151d28, 0x202e37, 0x394a50, 0x577277)
    /** Ardoise : acier. */
    val SLATE = ramp(0x202e37, 0x394a50, 0x577277, 0x819796, 0xa8b5b2, 0xc7cfcc)
    /** Gris clair à blanc : argent, acier poli. */
    val SILVER = ramp(0x394a50, 0x577277, 0x819796, 0xa8b5b2, 0xc7cfcc, 0xebede9)

    // ── Resurrect 64 ──
    /** Acier lavande jusqu'au blanc : une lame. */
    val STEEL = ramp(0x3e3546, 0x625565, 0x7f708a, 0x9babb2, 0xc7dcd0, 0xffffff)
    /** Bleu froid jusqu'au blanc : glace. */
    val ICE = ramp(0x323353, 0x484a77, 0x4d65b4, 0x4d9be6, 0x8fd3ff, 0xffffff)
    /** Rouge sombre à jaune : feu. */
    val FIRE = ramp(0x6e2727, 0xb33831, 0xea4f36, 0xf57d4a, 0xf79617, 0xf9c22b)
    /** Vert profond à jaune pâle : jade, poison. */
    val JADE = ramp(0x165a4c, 0x239063, 0x1ebc73, 0x91db69, 0xcddf6c, 0xfbff86)
    /** Bleu-vert jusqu'au blanc : lagon, esprit. */
    val TEAL = ramp(0x0b5e65, 0x0b8a8f, 0x0eaf9b, 0x30e1b9, 0x8ff8e2, 0xffffff)
    /** Prune à lilas jusqu'au blanc : magie. */
    val ARCANE = ramp(0x45293f, 0x6b3e75, 0x905ea9, 0xa884f3, 0xeaaded, 0xffffff)
    /** Brun rouge à pêche : cuivre. */
    val COPPER = ramp(0x7a3045, 0x9e4539, 0xcd683d, 0xe6904e, 0xfbb954, 0xfdcbb0)
    /** Prune à rose pâle. */
    val ROSE = ramp(0x753c54, 0xa24b6f, 0xcf657f, 0xed8099, 0xfca790, 0xfdcbb0)

    private fun ramp(vararg rgb: Int): IntArray = IntArray(rgb.size) { rgb[it] or (0xFF shl 24) }

    /** La clarté perçue d'une couleur (0 à 255). */
    fun light(c: Int): Int = ((c shr 16 and 255) * 299 + (c shr 8 and 255) * 587 + (c and 255) * 114) / 1000
}

/**
 * Une matière : une rampe de [PxRamps] et, pour chaque ton de la matière dans le dessin (du plus sombre au plus clair),
 * le rang qu'il prend dans la rampe. Ex. : l'acier d'une armure dessinée en trois gris → `PxMaterial(PxRamps.SLATE, 0, 1, 3)`.
 */
class PxMaterial(val ramp: IntArray, vararg val picks: Int) {
    /**
     * [color], l'un des tons [from] de la matière dans le dessin (du plus sombre au plus clair), dans cette matière.
     * Une couleur absente de [from] prend le rang du ton le plus proche en clarté. L'opacité est gardée.
     */
    fun paint(color: Int, from: IntArray): Int {
        var i = from.indexOf(color or (0xFF shl 24))
        if (i < 0) {
            val l = PxRamps.light(color)
            var best = Int.MAX_VALUE
            for (k in from.indices) { val d = Math.abs(PxRamps.light(from[k]) - l); if (d < best) { best = d; i = k } }
        }
        val pick = picks[i.coerceIn(0, picks.size - 1)].coerceIn(0, ramp.size - 1)
        return (color and (0xFF shl 24)) or (ramp[pick] and 0xFFFFFF)
    }

    /** La même, [steps] tons plus sombre (le fourreau d'une épée rangée, une ombre). */
    fun darker(steps: Int): PxMaterial = PxMaterial(ramp, *IntArray(picks.size) { (picks[it] - steps).coerceAtLeast(0) })
}
