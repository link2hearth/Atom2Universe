package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.crypto.rpg.engine.RpgFoe
import com.Atom2Universe.app.crypto.rpg.engine.RpgItem
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.crypto.rpg.engine.RpgState
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxSheet
import com.Atom2Universe.app.games.pixel.PxSprite

/**
 * Les images de l'idle RPG, tirées de `assets/rpg/sprites.txt`. Rien d'Android ici : le banc d'essai
 * s'en sert aussi. Le héros est assemblé à partir de ce qu'il porte ; chaque pièce a la matière de
 * son modèle et la couleur de sa rareté.
 */
class RpgArt(source: String) {
    val sheet = PxSheet(source)
    private val icons = HashMap<Int, PxSprite>()
    private val foes = HashMap<Int, Array<PxSprite>>()
    private val plain = HashMap<String, PxSprite>()

    /** Une image de la planche, à l'échelle 1 (icônes) ou 2 (décor). */
    fun sprite(name: String, scale: Int = 1): PxSprite = plain.getOrPut("$name@$scale") { sheet.custom(name, scale) }

    private fun pieceName(slot: RpgSlot, model: Int): String = when (slot) {
        RpgSlot.WEAPON -> "weapon_$model"; RpgSlot.HELMET -> "hat_$model"   // l'objet seul ; sur le héros : helm_N
        RpgSlot.ARMOR -> "body_$model"; RpgSlot.BOOTS -> "boots_$model"
        RpgSlot.SHIELD -> "shield_$model"; RpgSlot.GLOVES -> "gloves_$model"
        RpgSlot.RING -> "ring_$model"; RpgSlot.AMULET -> "amulet_$model"
    }

    /** L'icône d'une pièce (sac, fiches, butin qui tombe). */
    fun icon(item: RpgItem): PxSprite = icons.getOrPut((item.slot.ordinal * 8 + item.model) * 8 + item.rarity.ordinal) {
        sheet.custom(pieceName(item.slot, item.model), 2, MATERIAL[item.model], RARITY[item.rarity.ordinal])
    }

    /**
     * Les deux images d'un monstre du monde [world] ; sa couleur change tous les dix étages.
     * Un monstre dessiné une seule fois rend deux fois la même image : la bande le fait alors sautiller.
     */
    fun foe(world: Int, foe: RpgFoe, floor: Int): Array<PxSprite> {
        val tier = ((floor - 1) / 10) % TINTS.size
        return foes.getOrPut((world * 8 + foe.ordinal) * 16 + tier) {
            val look = WORLDS[world]
            val name = look.foes[foe.ordinal]
            val tint = TINTS[tier] ?: look.foeHull[foe.ordinal]
            val accent = name in ACCENT_TINTED
            val scale = if (foe.boss) 3 else 2
            val first = sheet.custom("${name}_0", scale, hull = if (!accent) tint else null, accent = if (accent) tint else null)
            val second = if (!sheet.has("${name}_1")) first
                else sheet.custom("${name}_1", scale, hull = if (!accent) tint else null, accent = if (accent) tint else null)
            arrayOf(first, second)
        }
    }

    /** Le minerai d'un monde : la même pépite, à sa couleur. */
    fun ore(world: Int): PxSprite = plain.getOrPut("ore#$world") { sheet.custom("ore", 1, hull = WORLDS[world].ore) }

    private val team = HashMap<Int, Array<PxSprite>>()

    /** Les trois images d'un compagnon : au repos, le second pas de sa marche, son action. */
    fun ally(ally: Int): Array<PxSprite> = team.getOrPut(ally) {
        val name = ALLY_NAMES[ally]
        val rest = sheet.custom("${name}_0", 2)
        arrayOf(rest, if (sheet.has("${name}_1")) sheet.custom("${name}_1", 2) else rest,
            if (sheet.has("${name}_2")) sheet.custom("${name}_2", 2) else rest)
    }

    /** Les deux images d'un familier. */
    fun pet(pet: Int): Array<PxSprite> = team.getOrPut(100 + pet) {
        arrayOf(sheet.custom("${PET_NAMES[pet]}_0", 2), sheet.custom("${PET_NAMES[pet]}_1", 2))
    }

    /** Le héros tel qu'il est habillé : à refaire seulement quand son équipement change ([HeroLook.matches]). */
    fun hero(state: RpgState): HeroLook = HeroLook(this, state)

    class HeroLook(art: RpgArt, state: RpgState) {
        private val signature = signatureOf(state)
        val legs: Array<PxSprite>
        val body: PxSprite
        val head: PxSprite
        /** La main : nue, ou gantée de la matière de ses gants. */
        val hand: PxSprite
        /** Le bouclier porté au bras, ou null. */
        val shield: PxSprite?
        /** Seize orientations de l'arme autour de sa poignée (0 = pointe en haut, sens horaire) ; null : mains nues. */
        val weapon: Array<PxSprite>?
        /** La couleur de la manche, celle du torse. */
        val sleeve: Int

        init {
            val s = art.sheet
            val boots = state.equippedIn(RpgSlot.BOOTS)
            legs = Array(4) { s.custom("legs_$it", 2, accent = boots?.let { b -> MATERIAL[b.model] }) }
            val armor = state.equippedIn(RpgSlot.ARMOR)
            body = if (armor == null) s.custom("body_n", 2) else s.custom("body_${armor.model}", 2, MATERIAL[armor.model], RARITY[armor.rarity.ordinal])
            sleeve = PxPal.of(PxPal.RAMPS.getValue(if (armor == null) "red" else MATERIAL[armor.model])[1])
            val helmet = state.equippedIn(RpgSlot.HELMET)
            head = if (helmet == null) s.custom("head_n", 2) else s.custom("helm_${helmet.model}", 2, MATERIAL[helmet.model], RARITY[helmet.rarity.ordinal])
            val gloves = state.equippedIn(RpgSlot.GLOVES)
            hand = s.custom("hand", 1, hull = gloves?.let { MATERIAL[it.model] })
            shield = state.equippedIn(RpgSlot.SHIELD)?.let { s.custom("shield_${it.model}", 1, MATERIAL[it.model], RARITY[it.rarity.ordinal]) }
            val sword = state.equippedIn(RpgSlot.WEAPON)
            weapon = sword?.let { s.rotations16(pivoted(s.custom("weapon_${it.model}", 2, MATERIAL[it.model], RARITY[it.rarity.ordinal]))) }
        }

        fun matches(state: RpgState): Boolean = signature == signatureOf(state)

        private companion object {
            fun signatureOf(state: RpgState): Long {
                var sig = 0L
                for (item in state.equipped) sig = sig * 64 + if (item == null) 0 else 1 + item.model * 8 + item.rarity.ordinal
                return sig
            }

            /** Replace l'arme dans une image dont le centre est sa poignée : c'est autour d'elle qu'elle tourne. */
            fun pivoted(s: PxSprite): PxSprite {
                val grip = s.h - GRIP
                val out = PxSprite(s.w, grip * 2, IntArray(s.w * grip * 2))
                for (y in 0 until minOf(s.h, out.h)) System.arraycopy(s.px, y * s.w, out.px, y * s.w, s.w)
                return out
            }

            const val GRIP = 5
        }
    }

    /**
     * Ce qui fait un monde à l'écran. [foes] : ses cinq monstres, dans l'ordre de [RpgFoe] (équilibré, rapide,
     * costaud, fragile, boss) ; [lift] : à quelle hauteur chacun vole. Les couleurs sont des lettres de [PxPal].
     */
    class WorldLook(
        val foes: Array<String>, val lift: IntArray, val ore: String,
        val skyTop: Char, val skyLow: Char, val far: Char, val near: Char, val edge: Char, val path: Char, val pathDark: Char,
        val trees: Array<String>, val props: Array<String>,
        val sun: Boolean = false, val clouds: Boolean = false, val ceiling: Boolean = false,
        val weather: Int = NONE, val landmark: Int = NONE,
        val foeHull: Array<String?> = arrayOfNulls(5),
    )

    companion object {
        /** Les planches de dessins, dans `assets/rpg/` : elles se lisent comme une seule. */
        val SHEETS = listOf("sprites", "worlds", "team", "gear")

        const val NONE = 0
        const val SNOW = 1
        const val EMBERS = 2
        const val PYRAMID = 1
        const val VOLCANO = 2

        /** Les mondes, dans l'ordre de RpgWorld : Prairie, Forêt, Grotte, Désert, Glace, Volcan. */
        val WORLDS = arrayOf(
            WorldLook(arrayOf("slime", "wasp", "boar", "shroom", "king"), intArrayOf(0, 12, 0, 0, 0), "lava",
                'j', 'k', 'u', 'f', 'e', 's', 'r', arrayOf("tree_0", "tree_1"),
                arrayOf("bush", "rock", "flower_0", "flower_1", "flower_2", "tuft"), sun = true, clouds = true),
            WorldLook(arrayOf("spider", "crow", "bear", "goblin", "treant"), intArrayOf(0, 14, 0, 0, 0), "stone",
                't', 'u', 'd', 'e', 'd', 'q', 'p', arrayOf("oak", "tree_1", "oak"),
                arrayOf("stump", "fern", "toadstool", "bush", "fern", "tuft")),
            WorldLook(arrayOf("skeleton", "bat", "golem", "ghost", "colossus"), intArrayOf(0, 12, 0, 4, 0), "white",
                '0', '1', '2', '3', '2', '4', '3', arrayOf("pillar", "crystal"),
                arrayOf("stalagmite", "crystal", "rock", "stalagmite", "crystal", "stalagmite"), ceiling = true,
                foeHull = arrayOf(null, "purple", null, null, null)),
            WorldLook(arrayOf("scorpion", "vulture", "cactus", "mummy", "emperor"), intArrayOf(0, 13, 0, 0, 0), "sun",
                'j', 'c', 'r', 's', 'r', 'c', 's', arrayOf("palm", "saguaro"),
                arrayOf("bones", "rock", "saguaro", "bones", "tuft", "rock"), sun = true, landmark = PYRAMID),
            WorldLook(arrayOf("wolf", "owl", "mammoth", "snowman", "yeti"), intArrayOf(0, 12, 0, 0, 0), "ice",
                'j', 'k', 'i', '5', '4', '6', '5', arrayOf("snowpine", "snowpine"),
                arrayOf("drift", "rock", "crystal", "drift", "drift", "rock"), clouds = true, weather = SNOW),
            WorldLook(arrayOf("imp", "phoenix", "magma", "slime", "dragon"), intArrayOf(0, 12, 0, 0, 0), "void",
                '1', '7', '0', 'p', '8', '2', '1', arrayOf("deadtree", "deadtree"),
                arrayOf("lavarock", "flame", "rock", "lavarock", "flame", "lavarock"), weather = EMBERS, landmark = VOLCANO,
                foeHull = arrayOf(null, null, null, "lava", null)),
        )
        private val ACCENT_TINTED = setOf("wasp", "shroom")

        /** Les compagnons, dans l'ordre de RpgAlly, et les familiers, dans l'ordre de RpgPet (un par monde). */
        val ALLY_NAMES = arrayOf("squire", "archer", "mage", "priest", "thief", "berserker")
        val PET_NAMES = arrayOf("slimelet", "fox", "bat", "scarab", "penguin", "dragonet")
        /** À quelle hauteur vole chaque familier (au-dessus des têtes) ; 0 : il trotte. */
        val PET_LIFT = intArrayOf(0, 0, 36, 0, 0, 36)

        /** La matière de chaque modèle de pièce : cuir, fer, acier, acier poli, écaille de dragon. */
        val MATERIAL = arrayOf("brown", "stone", "steel", "white", "void")
        /** La couleur de chaque rareté, de Commune à Mythique. */
        val RARITY = arrayOf("white", "green", "blue", "purple", "fire", "ruby")
        private val TINTS = arrayOf<String?>(null, "blue", "purple", "lava", "ice", "void")

        /** La couleur d'une rareté pour les cadres et les textes. */
        fun rarityColor(rarity: Int): Int = PxPal.of(PxPal.RAMPS.getValue(RARITY[rarity])[2])
    }
}
