package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.games.pixel.PxColor
import com.Atom2Universe.app.games.pixel.PxRamps
import com.Atom2Universe.app.games.pixel.PxVfx
import kotlin.math.min

/**
 * Les couleurs des coups donnés au toucher (onglet des options) : le joueur coche autant de couleurs trouvées qu'il
 * veut, et les coups passent de l'une à l'autre, dans l'ordre. La première, le blanc, est là dès le départ ; les autres
 * tombent des touchers ([RpgRules.TAP_COLOR_CHANCE]). La deuxième (null) est la couleur de l'arme du héros.
 * Les cochées sont gardées en bits dans [com.Atom2Universe.app.crypto.rpg.engine.RpgState.tapColors], les trouvées
 * dans `tapOwned` : 64 couleurs au plus, une par bit. Une couleur ajoutée va au bout, jamais au milieu (les bits des
 * sauvegardes ne bougent pas).
 */
internal object RpgTapColors {
    private fun ramp(vararg rgb: Int): IntArray = IntArray(rgb.size) { rgb[it] or (0xFF shl 24) }

    private val WHITE = ramp(0x5a6475, 0x8b93a6, 0xb9c0cc, 0xdde1e8, 0xffffff, 0xffffff)
    private val BONE = ramp(0x5a5040, 0x8a7d66, 0xb8aa8c, 0xd8ccb0, 0xeee4cc, 0xfff8e8)
    private val SMOKE = ramp(0x07070b, 0x101016, 0x1a1a22, 0x262632, 0x363646, 0x4c4c60)

    /** Six tons vifs dans la teinte de [color], du sombre au presque blanc (comme [PxVfx.tint], sans l'acier des gris). */
    private fun hue(color: Int): IntArray {
        var sat = 0f
        PxColor.hsv(color or (0xFF shl 24)) { sat = it[1] }
        val sv = floatArrayOf(1.1f, .35f, 1f, .55f, .95f, .78f, .8f, .95f, .45f, 1f, .12f, 1f)
        return IntArray(6) { k -> PxColor.hsv(color or (0xFF shl 24)) { it[1] = min(1f, sat * sv[k * 2]); it[2] = sv[k * 2 + 1] } }
    }

    /** Six tons sombres dans la teinte de [color] (sang, vin, nuit) : ils restent sombres jusqu'au plus clair. */
    private fun dark(color: Int): IntArray {
        var sat = 0f
        PxColor.hsv(color or (0xFF shl 24)) { sat = it[1] }
        val values = floatArrayOf(.14f, .24f, .36f, .5f, .64f, .78f)
        return IntArray(6) { k -> PxColor.hsv(color or (0xFF shl 24)) { it[1] = sat; it[2] = values[k] } }
    }

    val RAMPS: List<IntArray?> = listOf(
        // 0 à 15 : les premières (28/11/2026).
        WHITE, null, PxVfx.GOLD, PxRamps.FIRE, PxRamps.RED, PxRamps.ROSE, PxRamps.COPPER, PxRamps.AMBER, PxRamps.JADE,
        PxRamps.GREEN, PxRamps.TEAL, PxRamps.ICE, PxRamps.NAVY, PxRamps.ARCANE, PxRamps.VIOLET, PxRamps.TAN,
        // 16 à 63 (29/11/2026, sa demande : « plein d'autres »).
        // Rouges et oranges : cramoisi, écarlate, corail, saumon, pêche, mandarine, citrouille, safran.
        hue(0xDC143C), hue(0xFF2400), hue(0xFF7F50), hue(0xFA8072), hue(0xFFB07A), hue(0xFF8C1A), hue(0xE8661A), hue(0xF4C430),
        // Jaunes et verts : citron, fluo, chartreuse, citron vert, menthe, émeraude, sapin, olive, mousse.
        hue(0xFFF44F), hue(0xCCFF00), hue(0x7FFF00), hue(0xA0E000), hue(0x7FE8B0), hue(0x20C060), hue(0x2E8B3A), hue(0x9A9A30), hue(0x6B8E23),
        // Bleus-verts et bleus : mer, turquoise, eau, ciel, azur, cobalt, saphir, indigo, pervenche.
        hue(0x20B2AA), hue(0x40E0D0), hue(0x00E5FF), hue(0x6EC6FF), hue(0x2F8FFF), hue(0x2050D0), hue(0x1F3FBF), hue(0x4B30C0), hue(0x9090FF),
        // Violets et roses : lavande, lilas, orchidée, magenta, fuchsia, rose vif, chewing-gum, cerise, mauve, prune.
        hue(0xB497FF), hue(0xC8A2E8), hue(0xDA70D6), hue(0xFF30C0), hue(0xFF00FF), hue(0xFF69B4), hue(0xFF9ED2), hue(0xD2045A), hue(0xB07090), hue(0x8E4585),
        // Terres : rouille, chocolat, caramel, sable, bronze.
        hue(0xB7410E), dark(0x8B4A20), hue(0xC68E3F), hue(0xE0C080), hue(0xB08030),
        // Sombres : sang, vin, minuit, fumée.
        dark(0xB01010), dark(0x8E1A3A), dark(0x2A2AB0), SMOKE,
        // Neutres : os, argent, ardoise.
        BONE, PxRamps.SILVER, PxRamps.SLATE,
    )

    init { check(RAMPS.size == RpgRules.TAP_COLORS) }

    /**
     * Les rangs cochés dans [bits] parmi les trouvés [owned] ; le blanc seul si rien n'est coché. Gardés tant que les
     * bits ne changent pas : la bande le demande à chaque toucher. Le tableau rendu ne se modifie pas.
     */
    fun picked(bits: Long, owned: Long): IntArray {
        if (bits != pickedBits || owned != pickedOwned) {
            pickedBits = bits; pickedOwned = owned
            pickedRanks = RAMPS.indices.filter { (bits and owned) and (1L shl it) != 0L }.ifEmpty { listOf(0) }.toIntArray()
        }
        return pickedRanks
    }
    private var pickedBits = 0L
    private var pickedOwned = 0L
    private var pickedRanks = intArrayOf(0)
}
