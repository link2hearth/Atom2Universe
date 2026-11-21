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
 * Deux sources : [sheet], les icônes dessinées à la main (`assets/rpg/sprites.txt`), et [pack], tout le reste :
 * personnages, monstres, effets et décors du pack « Legacy Collection » (`pack_sprites.txt`, `pack_decor.txt`),
 * pièces d'équipement du « basic asset pack » (`pack_items.txt`). Dans le pack rien n'est retourné ni repeint :
 * c'est ici que chaque rôle reçoit son sens (l'équipe regarde à droite, les monstres à gauche) et ses couleurs.
 */
class RpgArt(source: String, packSource: String, retro: Boolean = false) {
    val sheet = PxSheet(source)
    val pack = PxPack(packSource).also { if (retro) it.filter = PxColor::retro }
    private val icons = HashMap<String, PxSprite>()
    private val foes = HashMap<Int, FoeLook>()
    private val plain = HashMap<String, PxSprite>()
    private val flips = HashMap<String, PxAnim>()

    /** Une image de la planche, à l'échelle 1 (icônes) ou 2 (décor). */
    fun sprite(name: String, scale: Int = 1): PxSprite = plain.getOrPut("$name@$scale") { sheet.custom(name, scale) }

    /** Le nom des dessins d'une pièce dans `pack_items.txt` : une amulette sur deux est un livre ([RpgItem.book]). */
    private fun pieceName(item: RpgItem): String = when (item.slot) {
        RpgSlot.WEAPON -> "weapon"; RpgSlot.HELMET -> "hat"
        RpgSlot.ARMOR -> "body"; RpgSlot.BOOTS -> "boots"
        RpgSlot.SHIELD -> "shield"; RpgSlot.GLOVES -> "gloves"
        RpgSlot.RING -> "ring"; RpgSlot.AMULET -> if (item.book) "book" else "amulet"
    } + "_" + item.model

    private val skins = HashMap<String, Int>()

    /**
     * L'icône d'une pièce (sac, fiches). Le « basic asset pack » donne à chaque emplacement et à chaque modèle
     * toute une série de dessins (`pack_items.txt` : `item_<emplacement>_<modèle>_<numéro>`) : chaque pièce en
     * reçoit un pour de bon, tiré de son identifiant, si bien que deux épées de fer ne se ressemblent pas.
     * La rareté se lit sur le cadre de la case, pas sur l'icône.
     */
    fun icon(item: RpgItem): PxSprite {
        val base = "item_" + pieceName(item)
        val count = skins.getOrPut(base) { var n = 0; while (pack.has(base + "_" + n)) n++; n }
        // L'identifiant est brassé pour que deux pièces tombées à la suite n'aient pas deux dessins voisins.
        val skin = (((item.id * 2654435761L) ushr 13) % count).toInt()
        return icons.getOrPut(base + "_" + skin) { pack.anim(base + "_" + skin).frames[0] }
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

    /**
     * Une bande de décor à l'heure [tone] : 0 le jour, puis l'après-midi doré, le crépuscule, la nuit. Seuls les
     * décors changent d'heure, jamais les personnages.
     */
    fun layer(name: String, tone: Int): PxAnim = if (tone == 0) pack.anim(name) else pack.anim(name, "tone$tone", TONES[tone])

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
            val t = TIERS[tier]
            val base = c.tint
            val recolor: ((Int) -> Int)? = when {
                tier == 0 -> base
                base == null -> { color -> PxColor.hsv(color) { it[0] += t[0]; it[1] *= t[1]; it[2] *= t[2] } }
                else -> { color -> PxColor.hsv(base(color)) { it[0] += t[0]; it[1] *= t[1]; it[2] *= t[2] } }
            }
            FoeLook(cast(c.name, c.flip, "w$world.$slot.$tier", recolor), c.lift, c.fps)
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

    private var lastHero: HeroLook? = null
    private val helmColors = HashMap<PxSprite, Int>()

    /** Le héros tel qu'il est habillé : le même tant que sa tenue ne change pas ([HeroLook.matches]). */
    fun hero(state: RpgState): HeroLook = lastHero?.takeIf { it.matches(state) } ?: HeroLook(this, state).also { lastHero = it }

    /**
     * La couleur du casque porté, ou 0 sans casque : celle qui revient le plus dans son icône, traits sombres
     * mis à part.
     */
    private fun helmColor(state: RpgState): Int {
        val helmet = state.equippedIn(RpgSlot.HELMET) ?: return 0
        return helmColors.getOrPut(icon(helmet)) {
            val count = HashMap<Int, Int>()
            var best = 0; var bestN = 0
            for (c in icon(helmet).px) {
                if (c ushr 24 < 128 || maxOf(c shr 16 and 255, c shr 8 and 255, c and 255) < 90) continue
                val n = (count[c] ?: 0) + 1
                count[c] = n
                if (n > bestN) { bestN = n; best = c }
            }
            best
        }
    }

    /**
     * L'animation [anim] du chevalier, recoiffé. Dans le pack sa chevelure monte en une haute mèche pointée vers
     * l'avant ; ici elle est ramenée à une coiffe basse et ronde : [HAIR_ROWS] rangées au-dessus du visage, la
     * plus haute rognée d'un pixel de chaque côté. [raw] est la même animation dans les couleurs du fichier : on
     * y retrouve, image par image, les cheveux (la touffe claire la plus haute) et le visage qui les touche.
     * Une image où le visage ne se voit pas (tête baissée) reste telle quelle.
     */
    private fun trimmed(anim: PxAnim, raw: PxAnim): PxAnim {
        val w = anim.w; val h = anim.h
        val frames = Array(anim.frames.size) { f ->
            val mask = raw.frames[f].px
            // Les cheveux : les pixels de leur couleur reliés au plus haut d'entre eux (le reste, de la même
            // couleur, est la traînée de l'épée).
            val start = mask.indexOfFirst { it in HAIR }
            if (start < 0) return@Array anim.frames[f]
            val hair = BooleanArray(w * h); hair[start] = true
            val todo = ArrayDeque<Int>(); todo.add(start)
            var x0 = w; var x1 = -1; var y1 = -1
            while (todo.isNotEmpty()) {
                val p = todo.removeLast(); val x = p % w; val y = p / w
                if (x < x0) x0 = x; if (x > x1) x1 = x; if (y > y1) y1 = y
                for (d in 0 until 4) {
                    val nx = x + NEAR_X[d]; val ny = y + NEAR_Y[d]
                    if (nx !in 0 until w || ny !in 0 until h) continue
                    val q = ny * w + nx
                    if (!hair[q] && mask[q] in HAIR) { hair[q] = true; todo.add(q) }
                }
            }
            // Le haut du visage : la première rangée de peau sous les cheveux ou juste devant.
            var face = -1
            scan@ for (y in start / w..minOf(h - 1, y1 + 4)) for (x in maxOf(0, x0 - 2)..minOf(w - 1, x1 + 3)) if (mask[y * w + x] in SKIN) { face = y; break@scan }
            val top = face - HAIR_ROWS
            if (face < 0 || top <= start / w) return@Array anim.frames[f]
            val px = anim.frames[f].px.copyOf()
            for (p in px.indices) {
                if (!hair[p]) continue
                val x = p % w; val y = p / w
                // Au-dessus de la coiffe : rien. Sa rangée du haut : seulement au-dessus de trois pixels de cheveux.
                if (y < top || y == top && !(x > 0 && x < w - 1 && hair[p + w - 1] && hair[p + w] && hair[p + w + 1])) px[p] = 0
            }
            PxSprite(w, h, px)
        }
        return PxAnim(frames, anim.ax, anim.ay, anim.restW, anim.restH, anim.base)
    }

    /** Ce qui habille le héros, en un seul nombre : son armure (modèle, rareté) et la couleur de son casque. */
    private fun outfit(state: RpgState): Long {
        val armor = state.equippedIn(RpgSlot.ARMOR)?.let { 1 + it.model * 8 + it.rarity.ordinal } ?: 0
        return armor.toLong() shl 32 or (helmColor(state).toLong() and 0xFFFFFFFFL)
    }

    /**
     * Le chevalier. Le pack n'en a qu'un : ce qu'il porte lui donne ses couleurs. L'armure fait le métal (selon
     * son modèle) et la cape (selon sa rareté) ; le casque recouvre sa chevelure, de sa propre couleur.
     * Sans armure il garde l'or et le rouge du dessin, sans casque ses cheveux clairs. Dans tous les cas sa
     * coiffure est celle de [trimmed], basse et ronde.
     */
    class HeroLook(private val art: RpgArt, state: RpgState) {
        private val signature = art.outfit(state)
        val idle: PxAnim
        val run: PxAnim
        val slash: PxAnim
        val hurt: PxAnim

        init {
            val armor = state.equippedIn(RpgSlot.ARMOR)
            val metal = armor?.let { METALS[it.model] }
            val cape = armor?.let { CAPES[it.rarity.ordinal] }
            var helm: FloatArray? = null
            val helmColor = art.helmColor(state)
            if (helmColor != 0) PxColor.hsv(helmColor) { helm = it.copyOf() }
            val recolor: ((Int) -> Int)? = if (signature == 0L) null else { color ->
                PxColor.hsv(color) {
                    val h = it[0]; val s = it[1]; val v = it[2]
                    val top = helm
                    if (cape != null && (h > .9f || h < .035f) && s > .45f) { it[0] = cape[0]; it[1] = s * cape[1]; it[2] *= cape[2] }
                    else if (metal != null && h in .035f..0.17f && s > .5f) { it[0] = metal[0]; it[1] = s * metal[1]; it[2] *= metal[2] }
                    // Les cheveux : deux tons clairs et peu colorés, que rien d'autre ne porte.
                    else if (top != null && s < .3f && v > .5f && h in .04f..0.14f) { it[0] = top[0]; it[1] = top[1]; it[2] = maxOf(top[2], .55f) * v / .96f }
                }
            }
            fun anim(name: String): PxAnim =
                art.trimmed(if (recolor == null) art.pack.anim(name) else art.pack.fresh(name, recolor), art.pack.raw(name))
            idle = anim("knight_idle")
            run = anim("knight_run")
            slash = anim("knight_slash")
            hurt = anim("knight_hurt")
        }

        fun matches(state: RpgState): Boolean = signature == art.outfit(state)

        private companion object {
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
     * vole (négative : les pieds plus bas que le bord du chemin), [tint] ses couleurs.
     */
    class Cast(val name: String, val flip: Boolean = false, val lift: Int = 0, val fps: Float = 6f,
               val tint: ((Int) -> Int)? = null)

    /** Un compagnon : ses trois dessins du pack ([idle] = [run] : il n'a que sa marche). */
    class AllyCast(val idle: String, val run: String, val act: String, val flip: Boolean = false, val idleFps: Float = 6f)

    /** Une bande de décor : elle se répète et défile à [speed] fois la vitesse du chemin, plus [drift] pixels par seconde. */
    class Layer(val name: String, val speed: Float, val drift: Float = 0f)

    /**
     * Un élément de décor posé de loin en loin : tous les [period] pixels, aux abscisses [at], dessiné avant la bande
     * [before]. [fps] > 0 : il s'anime (feu de camp, bougie). [lift] : de combien de pixels il est relevé au-dessus du bas de la bande.
     * [glow] : la couleur de sa lumière (0 : aucune), un halo tramé autour du haut du dessin, la flamme.
     */
    class Prop(val names: Array<String>, val period: Int, val at: IntArray, val speed: Float, val before: Int, val margin: Int,
               val fps: Float = 0f, val lift: Int = 0, val glow: Int = 0)

    /**
     * Ce qui fait un monde à l'écran. [foes] : ses quatre monstres dans l'ordre de [RpgFoe] (équilibré, rapide,
     * costaud, fragile), puis le boss des étages 1 à 50 et celui des étages 51 à 100. [path] : la couleur du
     * chemin, son ombre et son liseré, quand le décor du pack n'a pas de sol.
     */
    class WorldLook(val foes: Array<Cast>, val ore: String, val layers: Array<Layer>, val props: Array<Prop> = emptyArray(),
                    val path: IntArray? = null, val weather: Int = NONE, val cycle: Boolean = false)

    companion object {
        /** La planche d'icônes dessinée à la main et celles des packs, dans `assets/rpg/` : chaque groupe se lit comme une seule. */
        val SHEETS = listOf("sprites")
        val PACKS = listOf("pack_sprites", "pack_decor", "pack_items", "pack_academie")

        /** La hauteur de la coiffe du héros : tant de rangées de cheveux au-dessus de son visage. */
        private const val HAIR_ROWS = 3
        /** Dans `pack_sprites.txt`, les deux tons des cheveux du chevalier et les deux de sa peau. */
        private val HAIR = setOf(0xFFF5D8B9.toInt(), 0xFFA79685.toInt())
        private val SKIN = setOf(0xFFCD9152.toInt(), 0xFFFFC88D.toInt())
        private val NEAR_X = intArrayOf(1, -1, 0, 0)
        private val NEAR_Y = intArrayOf(0, 0, 1, -1)

        const val NONE = 0
        const val SNOW = 1
        const val EMBERS = 2

        private fun shift(h: Float = 0f, s: Float = 1f, v: Float = 1f): (Int) -> Int =
            { color -> PxColor.hsv(color) { it[0] += h; it[1] *= s; it[2] *= v } }

        /** Tout dans une seule teinte : les ombres et les lumières du dessin restent. */
        private fun paint(h: Float, s: Float = 1f, v: Float = 1f, add: Float = 0f): (Int) -> Int =
            { color -> PxColor.hsv(color) { it[0] = h; it[1] *= s; it[2] = it[2] * v + add } }

        private fun rgb(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

        /** Chaque couleur multipliée canal par canal : l'heure du jour d'un décor. */
        private fun light(r: Float, g: Float, b: Float): (Int) -> Int = { c ->
            rgb(((c shr 16 and 255) * r).toInt().coerceIn(0, 255), ((c shr 8 and 255) * g).toInt().coerceIn(0, 255), ((c and 255) * b).toInt().coerceIn(0, 255))
        }

        /** Les heures d'un décor : le jour (rien à changer), l'après-midi doré, le crépuscule rose, la nuit bleue. */
        private val TONES = arrayOf(light(1f, 1f, 1f), light(1.18f, 1f, .66f), light(.98f, .66f, .82f), light(.34f, .42f, .72f))

        /** Les mondes, dans l'ordre de RpgWorld : Prairie, Forêt, Grotte, Désert, Glace, Volcan. */
        val WORLDS = arrayOf(
            WorldLook(arrayOf(Cast("snake", flip = true), Cast("bird", flip = true, lift = 30, fps = 10f), Cast("froggy", fps = 9f),
                Cast("shroom", flip = true, fps = 8f), Cast("lancer", fps = 5f), Cast("toad", flip = true, fps = 5f)), "lava",
                arrayOf(Layer("w0_back", .04f), Layer("w0_forest", .18f), Layer("w0_grass", 1f)),
                // Du plus loin au plus près : un hameau (trois couleurs de toit) et son feu de camp, plus loin que les arbres ;
                // puis les arbres et les pins ; enfin des buissons et des barrières devant l'herbe.
                arrayOf(Prop(arrayOf("house_a0", "house_a1", "house_a2"), 1500, intArrayOf(400, 1000, 1400), .35f, 2, 150, lift = 20),
                    Prop(arrayOf("prop_fire"), 1500, intArrayOf(480), .35f, 2, 150, fps = 9f, lift = 18),
                    Prop(arrayOf("w0_tree"), 740, intArrayOf(250, 580), .6f, 2, 150),
                    Prop(arrayOf("prop_pine"), 1480, intArrayOf(1160, 400), .6f, 2, 150, lift = 8),
                    // Les gros buissons ne sont plus sur le chemin : ils reculent dans le décor, au pied des arbres.
                    Prop(arrayOf("prop_bush", "prop_bushflower"), 740, intArrayOf(60, 420), .6f, 2, 150),
                    Prop(arrayOf("prop_tuft", "prop_fence", "prop_tuft"), 900, intArrayOf(90, 410, 700), 1f, 3, 0, lift = 8)),
                cycle = true),
            WorldLook(arrayOf(Cast("wolf", flip = true, fps = 9f), Cast("crow", lift = 32, fps = 5f), Cast("merman", fps = 3f),
                Cast("shroom", flip = true, fps = 8f, tint = shift(.78f, 1.1f, .9f)), Cast("treant", lift = -11, fps = 5f), Cast("ogre", fps = 5f)), "stone",
                arrayOf(Layer("w1_back", .12f), Layer("w1_middle", .35f), Layer("w1_front", 1f))),
            WorldLook(arrayOf(Cast("reaper", flip = true, fps = 7f), Cast("wisp", flip = true, lift = 24), Cast("ghost", lift = 4),
                Cast("lizard", flip = true, fps = 8f, tint = shift(-.3f, .9f, 1.1f)), Cast("skull", lift = 6, fps = 5f), Cast("jumper", fps = 5f)), "white",
                arrayOf(Layer("w2_back", .1f), Layer("w2_arch", .22f), Layer("w2_walls", .4f), Layer("w2_floor", 1f)),
                arrayOf(Prop(arrayOf("w2_crystal1", "w2_crystal2"), 570, intArrayOf(60, 250, 440), 1f, 4, 40),
                    // Des bougies de toutes les couleurs, posées au sol : elles éclairent autour d'elles.
                    Prop(arrayOf("prop_candle_red", "prop_candle_blue", "prop_candle_green", "prop_candle_violet", "prop_candle_cream"), 880,
                        intArrayOf(150, 330, 520, 640, 790), 1f, 4, 20, fps = 7f, lift = 10, glow = rgb(255, 170, 60)))),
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

        /** La couleur de chaque rareté, de Commune à Mythique. */
        val RARITY = arrayOf("white", "green", "blue", "purple", "fire", "ruby")
        /**
         * Tous les dix étages, les monstres changent de couleur : leur teinte tourne un peu, ils pâlissent ou
         * foncent (teinte +, saturation ×, valeur ×). Des écarts doux : une teinte qui tourne franchement donnait
         * des couleurs criardes.
         */
        private val TIERS = arrayOf(floatArrayOf(0f, 1f, 1f), floatArrayOf(.06f, .85f, 1.05f), floatArrayOf(-.07f, .8f, .92f),
            floatArrayOf(.13f, .65f, 1.08f), floatArrayOf(-.13f, .7f, .85f), floatArrayOf(0f, .4f, 1.12f))

        /** La couleur d'une rareté pour les cadres et les textes. */
        fun rarityColor(rarity: Int): Int = PxPal.of(PxPal.RAMPS.getValue(RARITY[rarity])[2])
    }
}
