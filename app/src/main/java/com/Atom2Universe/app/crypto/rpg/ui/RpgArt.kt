package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.crypto.rpg.engine.RpgFoe
import com.Atom2Universe.app.crypto.rpg.engine.RpgItem
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.crypto.rpg.engine.RpgState
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
import com.Atom2Universe.app.games.pixel.PxAnim
import com.Atom2Universe.app.games.pixel.PxColor
import com.Atom2Universe.app.games.pixel.PxPack
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxSheet
import com.Atom2Universe.app.games.pixel.PxSprite

/**
 * Les images de l'idle RPG. Rien d'Android ici : le banc d'essai s'en sert aussi.
 *
 * Deux sources : [sheet], les planches dessinées à la main (`assets/rpg/sprites.txt` et ses voisines : icônes,
 * pièces d'équipement, Roi Slime), et [pack], les personnages, monstres, effets et décors tirés du pack
 * « Legacy Collection » (`pack_sprites.txt`, `pack_decor.txt`). Dans le pack rien n'est retourné ni repeint :
 * c'est ici que chaque rôle reçoit son sens (l'équipe regarde à droite, les monstres à gauche) et ses couleurs.
 */
class RpgArt(source: String, packSource: String, retro: Boolean = false) {
    val sheet = PxSheet(source)
    val pack = PxPack(packSource).also { if (retro) it.filter = PxColor::retro }
    private val icons = HashMap<Int, PxSprite>()
    private val foes = HashMap<Int, FoeLook>()
    private val plain = HashMap<String, PxSprite>()
    private val flips = HashMap<String, PxAnim>()

    /** Une image de la planche, à l'échelle 1 (icônes) ou 2 (décor). */
    fun sprite(name: String, scale: Int = 1): PxSprite = plain.getOrPut("$name@$scale") { sheet.custom(name, scale) }

    private fun pieceName(slot: RpgSlot, model: Int): String = when (slot) {
        RpgSlot.WEAPON -> "weapon_$model"; RpgSlot.HELMET -> "hat_$model"
        RpgSlot.ARMOR -> "body_$model"; RpgSlot.BOOTS -> "boots_$model"
        RpgSlot.SHIELD -> "shield_$model"; RpgSlot.GLOVES -> "gloves_$model"
        RpgSlot.RING -> "ring_$model"; RpgSlot.AMULET -> "amulet_$model"
    }

    private val skins = HashMap<Int, Int>()

    /**
     * L'icône d'une pièce (sac, fiches). Le « basic asset pack » donne à chaque emplacement et à chaque modèle
     * toute une série de dessins (`pack_items.txt` : `item_<emplacement>_<modèle>_<numéro>`) : chaque pièce en
     * reçoit un pour de bon, tiré de son identifiant, si bien que deux épées de fer ne se ressemblent pas.
     * La rareté se lit sur le cadre de la case, pas sur l'icône.
     */
    fun icon(item: RpgItem): PxSprite {
        val kind = item.slot.ordinal * 8 + item.model
        val base = "item_" + pieceName(item.slot, item.model)
        val count = skins.getOrPut(kind) { var n = 0; while (pack.has(base + "_" + n)) n++; n }
        if (count == 0) return icons.getOrPut(kind * 8 + item.rarity.ordinal) {
            sheet.custom(pieceName(item.slot, item.model), 2, MATERIAL[item.model], RARITY[item.rarity.ordinal])
        }
        // L'identifiant est brassé pour que deux pièces tombées à la suite n'aient pas deux dessins voisins.
        val skin = (((item.id * 2654435761L) ushr 13) % count).toInt()
        return icons.getOrPut(1000 + kind * 1000 + skin) { pack.anim(base + "_" + skin).frames[0] }
    }

    private val small = HashMap<PxSprite, PxSprite>()

    /** La même icône à la moitié de sa taille : le butin qui vole vers le sac, dans la bande. */
    fun loot(item: RpgItem): PxSprite {
        val big = icon(item)
        if (big.w <= 36) return big
        return small.getOrPut(big) {
            val w = big.w / 2; val h = big.h / 2
            PxSprite(w, h, IntArray(w * h) { big.px[(it / w) * 2 * big.w + (it % w) * 2] })
        }
    }

    /** Un dessin du pack tel quel (effets, décors). */
    fun anim(name: String): PxAnim = pack.anim(name)

    /** Un dessin du pack, repeint et retourné au besoin. */
    private fun cast(name: String, flip: Boolean, key: String = "", recolor: ((Int) -> Int)? = null): PxAnim {
        val a = pack.anim(name, key, recolor)
        return if (flip) flips.getOrPut("$name|$key") { a.flipped() } else a
    }

    /** Un monstre à l'écran : son animation (il regarde à gauche), la hauteur où il vole, sa cadence. */
    class FoeLook(val anim: PxAnim, val lift: Int, val fps: Float)

    /**
     * Le monstre [foe] du monde [world]. Sa couleur change tous les dix étages ; le boss n'est pas le même
     * dans la première moitié du monde et dans la seconde.
     */
    fun foe(world: Int, foe: RpgFoe, floor: Int): FoeLook {
        val late = floor > RpgWorld.GATE / 2
        val slot = if (foe.boss && late) 5 else foe.ordinal
        // Le second boss arrive dans ses propres couleurs : pour lui, les dizaines se comptent depuis son premier étage.
        val tier = ((floor - 1 - if (slot == 5) RpgWorld.GATE / 2 else 0) / 10) % TIERS.size
        return foes.getOrPut((world * 8 + slot) * 16 + tier) {
            val c = WORLDS[world].foes[slot]
            if (c.drawn) {
                // Le Roi Slime, dessiné à la main : il garde ses deux images et les teintes des planches.
                val tint = TINTS[tier]
                val first = sheet.custom("${c.name}_0", 3, hull = tint)
                val second = if (sheet.has("${c.name}_1")) sheet.custom("${c.name}_1", 3, hull = tint) else first
                FoeLook(PxAnim(arrayOf(first, second), first.w / 2, first.h, first.w, first.h), 0, 2.6f)
            } else {
                val shift = TIERS[tier]
                val base = c.tint
                val recolor: ((Int) -> Int)? = when {
                    shift == 0f -> base
                    base == null -> { color -> PxColor.hsv(color) { it[0] += shift } }
                    else -> { color -> PxColor.hsv(base(color)) { it[0] += shift } }
                }
                FoeLook(cast(c.name, c.flip, "w$world.$slot.$tier", recolor), c.lift, c.fps)
            }
        }
    }

    /** Le minerai d'un monde : la même pépite, à sa couleur. */
    fun ore(world: Int): PxSprite = plain.getOrPut("ore#$world") { sheet.custom("ore", 1, hull = WORLDS[world].ore) }

    /** Un compagnon : au repos, en marche, en action. Il regarde à droite. */
    class AllyLook(val idle: PxAnim, val run: PxAnim, val act: PxAnim, val idleFps: Float)

    private val team = HashMap<Int, AllyLook>()
    private val pets = HashMap<Int, PxAnim>()

    fun ally(ally: Int): AllyLook = team.getOrPut(ally) {
        val a = ALLIES[ally]
        val run = cast(a.run, a.flip)
        // Le porte-lanterne n'a que sa marche : au repos, il se balance sur ses deux premières images.
        val idle = if (a.idle == a.run) run.pick(0, 1) else cast(a.idle, a.flip)
        AllyLook(idle, run, cast(a.act, a.flip), a.idleFps)
    }

    /** Un familier, qui regarde à droite. */
    fun pet(pet: Int): PxAnim = pets.getOrPut(pet) { cast(PETS[pet].name, PETS[pet].flip) }

    /** Le héros tel qu'il est habillé : à refaire seulement quand son armure change ([HeroLook.matches]). */
    fun hero(state: RpgState): HeroLook = HeroLook(this, state)

    /**
     * Le chevalier. Le pack n'en a qu'un : l'armure portée lui donne ses couleurs, le métal selon son modèle,
     * la cape selon sa rareté. Sans armure, il garde l'or et le rouge du dessin.
     */
    class HeroLook(art: RpgArt, state: RpgState) {
        private val signature = signatureOf(state)
        val idle: PxAnim
        val run: PxAnim
        val slash: PxAnim
        val hurt: PxAnim

        init {
            val armor = state.equippedIn(RpgSlot.ARMOR)
            var recolor: ((Int) -> Int)? = null
            if (armor != null) {
                val metal = METALS[armor.model]; val cape = CAPES[armor.rarity.ordinal]
                recolor = { color ->
                    PxColor.hsv(color) {
                        val h = it[0]; val s = it[1]
                        if ((h > .9f || h < .035f) && s > .45f) { it[0] = cape[0]; it[1] = s * cape[1]; it[2] *= cape[2] }
                        else if (h in .035f..0.17f && s > .5f) { it[0] = metal[0]; it[1] = s * metal[1]; it[2] *= metal[2] }
                    }
                }
            }
            val key = "outfit$signature"
            idle = art.pack.anim("knight_idle", key, recolor)
            run = art.pack.anim("knight_run", key, recolor)
            slash = art.pack.anim("knight_slash", key, recolor)
            hurt = art.pack.anim("knight_hurt", key, recolor)
        }

        fun matches(state: RpgState): Boolean = signature == signatureOf(state)

        private companion object {
            fun signatureOf(state: RpgState): Int =
                state.equippedIn(RpgSlot.ARMOR)?.let { 1 + it.model * 8 + it.rarity.ordinal } ?: 0

            /** Le métal de chaque modèle d'armure (teinte, saturation ×, valeur ×) : cuir, fer, acier, acier poli, écaille. */
            val METALS = arrayOf(floatArrayOf(.07f, .75f, .75f), floatArrayOf(.6f, .12f, .85f), floatArrayOf(.6f, .4f, .95f),
                floatArrayOf(.13f, .12f, 1.25f), floatArrayOf(.78f, .6f, .7f))
            /** La cape de chaque rareté, de Commune à Mythique : grise, verte, bleue, violette, orange, rubis. */
            val CAPES = arrayOf(floatArrayOf(0f, 0f, 1.25f), floatArrayOf(.36f, 1f, .9f), floatArrayOf(.6f, 1f, 1.05f),
                floatArrayOf(.78f, 1f, 1.05f), floatArrayOf(.08f, 1f, 1.25f), floatArrayOf(.97f, 1.1f, 1.2f))
        }
    }

    /**
     * Un rôle tenu par un dessin : [name] dans le pack, [flip] s'il faut le retourner, [lift] la hauteur où il
     * vole (négative : les pieds plus bas que le bord du chemin), [tint] ses couleurs. [drawn] : dessiné à la
     * main dans les planches, pas dans le pack.
     */
    class Cast(val name: String, val flip: Boolean = false, val lift: Int = 0, val fps: Float = 6f,
               val tint: ((Int) -> Int)? = null, val drawn: Boolean = false)

    /** Un compagnon : ses trois dessins du pack ([idle] = [run] : il n'a que sa marche). */
    class AllyCast(val idle: String, val run: String, val act: String, val flip: Boolean = false, val idleFps: Float = 6f)

    /** Une bande de décor : elle se répète et défile à [speed] fois la vitesse du chemin, plus [drift] pixels par seconde. */
    class Layer(val name: String, val speed: Float, val drift: Float = 0f)

    /** Un élément de décor posé de loin en loin : tous les [period] pixels, aux abscisses [at], dessiné avant la bande [before]. */
    class Prop(val names: Array<String>, val period: Int, val at: IntArray, val speed: Float, val before: Int, val margin: Int)

    /**
     * Ce qui fait un monde à l'écran. [foes] : ses quatre monstres dans l'ordre de [RpgFoe] (équilibré, rapide,
     * costaud, fragile), puis le boss des étages 1 à 50 et celui des étages 51 à 100. [path] : la couleur du
     * chemin, son ombre et son liseré, quand le décor du pack n'a pas de sol.
     */
    class WorldLook(val foes: Array<Cast>, val ore: String, val layers: Array<Layer>, val props: Array<Prop> = emptyArray(),
                    val path: IntArray? = null, val weather: Int = NONE)

    companion object {
        /** Les planches dessinées à la main et celles du pack, dans `assets/rpg/` : chaque groupe se lit comme une seule. */
        val SHEETS = listOf("sprites", "worlds", "team", "gear")
        val PACKS = listOf("pack_sprites", "pack_decor", "pack_items")

        const val NONE = 0
        const val SNOW = 1
        const val EMBERS = 2

        private fun shift(h: Float = 0f, s: Float = 1f, v: Float = 1f): (Int) -> Int =
            { color -> PxColor.hsv(color) { it[0] += h; it[1] *= s; it[2] *= v } }

        /** Tout dans une seule teinte : les ombres et les lumières du dessin restent. */
        private fun paint(h: Float, s: Float = 1f, v: Float = 1f, add: Float = 0f): (Int) -> Int =
            { color -> PxColor.hsv(color) { it[0] = h; it[1] *= s; it[2] = it[2] * v + add } }

        private fun rgb(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

        /** Les mondes, dans l'ordre de RpgWorld : Prairie, Forêt, Grotte, Désert, Glace, Volcan. */
        val WORLDS = arrayOf(
            WorldLook(arrayOf(Cast("snake", flip = true), Cast("bird", flip = true, lift = 30, fps = 10f), Cast("froggy", fps = 9f),
                Cast("shroom", flip = true, fps = 8f), Cast("king", drawn = true), Cast("toad", flip = true, fps = 5f)), "lava",
                arrayOf(Layer("w0_back", .04f), Layer("w0_forest", .18f), Layer("w0_grass", 1f)),
                arrayOf(Prop(arrayOf("w0_tree"), 740, intArrayOf(250, 580), .6f, 2, 150))),
            WorldLook(arrayOf(Cast("wolf", flip = true, fps = 9f), Cast("crow", lift = 32, fps = 5f), Cast("merman", fps = 3f),
                Cast("shroom", flip = true, fps = 8f, tint = shift(.78f, 1.1f, .9f)), Cast("lancer", fps = 5f), Cast("ogre", fps = 5f)), "stone",
                arrayOf(Layer("w1_back", .12f), Layer("w1_middle", .35f), Layer("w1_front", 1f))),
            WorldLook(arrayOf(Cast("reaper", flip = true, fps = 7f), Cast("wisp", flip = true, lift = 24), Cast("ghost", lift = 4),
                Cast("lizard", flip = true, fps = 8f, tint = shift(-.3f, .9f, 1.1f)), Cast("skull", lift = 6, fps = 5f), Cast("jumper", fps = 5f)), "white",
                arrayOf(Layer("w2_back", .1f), Layer("w2_arch", .22f), Layer("w2_walls", .4f), Layer("w2_floor", 1f)),
                arrayOf(Prop(arrayOf("w2_crystal1", "w2_crystal2"), 570, intArrayOf(60, 250, 440), 1f, 4, 40))),
            WorldLook(arrayOf(Cast("bug", fps = 8f), Cast("crow", lift = 32, fps = 5f, tint = shift(.45f, .6f, 1.5f)),
                Cast("snake", flip = true, tint = shift(-.28f, 1.1f, 1.1f)), Cast("reaper", flip = true, fps = 7f, tint = shift(.12f, .8f, 1.2f)),
                Cast("mummy", lift = -4, fps = 5f), Cast("beast", tint = paint(.11f, .75f, 1.15f, .05f))), "sun",
                arrayOf(Layer("w3_back", 0f), Layer("w3_clouds", .03f, 2f), Layer("w3_far", .08f), Layer("w3_canyon", .2f), Layer("w3_front", .6f)),
                path = intArrayOf(rgb(214, 150, 96), rgb(150, 86, 70), rgb(244, 196, 130))),
            WorldLook(arrayOf(Cast("wolf", flip = true, fps = 9f, tint = shift(0f, .3f, 1.25f)), Cast("bird_white", flip = true, lift = 30, fps = 10f),
                Cast("ghost", lift = 4, tint = shift(0f, .7f, 1.6f)), Cast("wisp", flip = true, lift = 24, tint = shift(-.3f)),
                Cast("ogre_bare", fps = 5f, tint = paint(.58f, .45f, .95f, .06f)), Cast("nightmare", lift = -9, fps = 5f)), "ice",
                arrayOf(Layer("w4_back", 0f), Layer("w4_far", .05f), Layer("w4_mid", .1f), Layer("w4_firs", .3f), Layer("w4_near", .6f)),
                path = intArrayOf(rgb(214, 228, 244), rgb(150, 176, 214), rgb(244, 248, 255)), weather = SNOW),
            WorldLook(arrayOf(Cast("hound", fps = 10f), Cast("imp", lift = 28, fps = 8f), Cast("merman", fps = 3f, tint = paint(.03f, 1.3f, 1.15f)),
                Cast("skull", lift = 6, fps = 5f, tint = shift(-.05f, 1.6f, 1f)), Cast("beast"), Cast("dragon")), "void",
                arrayOf(Layer("w5_back", .15f), Layer("w5_rocks", .45f), Layer("w5_lava", .8f, 6f)),
                path = intArrayOf(rgb(58, 34, 48), rgb(30, 18, 30), rgb(120, 60, 50)), weather = EMBERS),
        )

        /**
         * Les compagnons, dans l'ordre de RpgAlly : Bretteuse, Fusilier, Porte-lanterne, Danseuse, Lapin, Loup-garou
         * (le lapin et le loup-garou n'ont pas de geste d'attaque : ils chargent en courant). Et les familiers, dans l'ordre de RpgPet (un par monde) : Champignon, Loup, Corbeau, Lézard,
         * Oiseau blanc, Diablotin.
         */
        private val ALLIES = arrayOf(
            AllyCast("sword_idle", "sword_run", "sword_act"),
            AllyCast("gunner_idle", "gunner_run", "gunner_act"),
            AllyCast("lantern", "lantern", "lantern", idleFps = 2.5f),
            AllyCast("dancer_idle", "dancer_run", "dancer_act", flip = true, idleFps = 7f),
            AllyCast("bunny_idle", "bunny_run", "bunny_run"),
            AllyCast("werewolf", "werewolf_run", "werewolf_run"),
        )
        private val PETS = arrayOf(Cast("shroom"), Cast("wolf"), Cast("crow", flip = true), Cast("lizard"), Cast("bird_white"), Cast("imp"))
        /**
         * À quelle hauteur vole chaque familier ; 0 : il trotte. Le corbeau plane juste au-dessus du loup, le
         * diablotin au-dessus du lézard, l'oiseau blanc au-dessus des têtes du héros et de la bretteuse.
         */
        val PET_LIFT = intArrayOf(0, 0, 25, 0, 42, 16)

        /** La matière de chaque modèle de pièce : cuir, fer, acier, acier poli, écaille de dragon. */
        val MATERIAL = arrayOf("brown", "stone", "steel", "white", "void")
        /** La couleur de chaque rareté, de Commune à Mythique. */
        val RARITY = arrayOf("white", "green", "blue", "purple", "fire", "ruby")
        /** Tous les dix étages, les monstres changent de couleur : de combien leur teinte tourne (dessins du pack)… */
        private val TIERS = floatArrayOf(0f, .12f, .3f, .5f, .68f, .85f)
        /** … et la couleur de coque des monstres dessinés à la main. */
        private val TINTS = arrayOf<String?>(null, "blue", "purple", "lava", "ice", "void")

        /** La couleur d'une rareté pour les cadres et les textes. */
        fun rarityColor(rarity: Int): Int = PxPal.of(PxPal.RAMPS.getValue(RARITY[rarity])[2])
    }
}
