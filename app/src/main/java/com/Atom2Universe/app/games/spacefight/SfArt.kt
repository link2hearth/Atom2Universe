package com.Atom2Universe.app.games.spacefight

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Toutes les images du jeu, prêtes à l'emploi : celles de la planche et celles qui se calculent. */
class SfArt(val sheet: SfSprites) {
    // Le vaisseau du joueur : une coque (sa forme) et une livrée (ses couleurs), choisies au hangar.
    // Une livrée animée a plusieurs jeux d'images qui se relaient.
    private var frames: Array<Array<SfSprite>> = arrayOf(Array(5) { sheet["player${it + 1}"] })
    private var hull = 0
    private val previews = HashMap<Int, SfSprite>()

    /** Le vaisseau du plus nu (arme au niveau 1) au plus armé (niveau 5). */
    val ship: Array<SfSprite> get() = frames[0]

    /** L'image du vaisseau pour un niveau d'arme, à l'instant [t] (les livrées animées changent de teinte). */
    fun shipAt(power: Int, t: Float): SfSprite = frames[if (frames.size == 1) 0 else (t * 8f).toInt().mod(frames.size)][power - 1]

    /** Écart des réacteurs de nacelle par rapport à l'axe, 0 si ce niveau n'en a pas. */
    fun pods(power: Int): Int = HULLS[hull].pods[power - 1]

    /** Habille le vaisseau : [hullIndex] dans [HULLS], [skinIndex] dans [SKINS]. */
    fun dress(hullIndex: Int, skinIndex: Int) {
        hull = hullIndex.coerceIn(0, HULLS.size - 1)
        val k = SKINS[skinIndex.coerceIn(0, SKINS.size - 1)]
        val names = HULLS[hull].sprites
        frames = if (k.rainbow) Array(RAINBOW.size) { c -> Array(5) { sheet.variant(names[it], k.hull, RAINBOW[c], k.glass) } }
        else arrayOf(Array(5) { sheet.variant(names[it], k.hull, k.accent, k.glass) })
        flame = arrayOf(flame(5, k.flame), flame(3, k.flame))
    }

    /** Une coque dans une livrée, à sa plus belle taille, pour la vitrine du hangar. */
    fun preview(hullIndex: Int, skinIndex: Int, t: Float): SfSprite {
        val k = SKINS[skinIndex]
        val c = if (k.rainbow) (t * 8f).toInt().mod(RAINBOW.size) else 0
        return previews.getOrPut(hullIndex * 1000 + skinIndex * 10 + c) {
            sheet.variant(HULLS[hullIndex].sprites[4], k.hull, if (k.rainbow) RAINBOW[c] else k.accent, k.glass)
        }
    }

    val player: SfSprite get() = ship[2]
    /** Le peuple de la mission en cours : suffixe des sprites d'ennemis (« _steam »…), « * » pour un mélange. */
    var faction = ""

    fun foe(name: String, salt: Int): SfSprite? {
        val f = if (faction == "*") FACTIONS[salt % FACTIONS.size] else faction
        return sheet.find(name + f) ?: sheet.find(name)
    }
    val option = sheet["option"]
    val shotVulcan = sheet["shot_v"]
    val shotLaser = sheet["shot_l"]
    val missile = sheet.rotations("missile")
    val needle = sheet.rotations("needle")
    val medal = arrayOf(sheet["medal1"], sheet["medal2"])
    val pow = arrayOf(sheet["pow_r"], sheet.tinted("pow_r", "fire", "blue"), sheet.tinted("pow_r", "fire", "green"))
    val itemBomb = sheet["item_bomb"]
    val itemLife = sheet["item_life"]
    val itemOption = sheet["item_option"]
    val pod = sheet["pod"]
    val iconLife = sheet["icon_life"]
    val iconBomb = sheet["icon_bomb"]

    /** Les petites icônes des huit armes (5 × 5), blanches sur rien : affichage et gemmes. */
    val weaponIcons: Array<SfSprite> = Array(SfWorld.WEAPONS) { icon(ICONS[it], SfPal.WHITE, SfPal.BLACK) }

    /** Les gemmes d'escadrille : un losange taillé dans la couleur de l'arme, son icône au centre. */
    val gems: Array<SfSprite> = Array(SfWorld.WEAPONS) { gem(GEM_RAMPS[it], ICONS[it]) }

    /** Le cœur du prisme : un losange blanc cerclé de violet, qui scintille. */
    val prismCore = arrayOf(diamond(3, "lmn6"), diamond(3, "mno6"))

    /** L'étoile de nova : une croix dorée qui tourne d'un huitième de tour à chaque image. */
    val novaStar = arrayOf(star(false), star(true))

    private val rims = java.util.IdentityHashMap<SfSprite, Array<SfSprite?>>()

    /** Le même dessin, son liseré noir repeint de la couleur de l'arme [weapon]. */
    fun rim(s: SfSprite, weapon: Int): SfSprite {
        val set = rims.getOrPut(s) { arrayOfNulls(SfWorld.WEAPONS) }
        return set[weapon] ?: run {
            val c = SfWorld.POW_COLORS[weapon]
            val px = IntArray(s.px.size) { i ->
                val v = s.px[i]
                if (v != SfPal.BLACK) v else {
                    val x = i % s.w; val y = i / s.w
                    val edge = x == 0 || y == 0 || x == s.w - 1 || y == s.h - 1 || s.px[i - 1] == 0 || s.px[i + 1] == 0 || s.px[i - s.w] == 0 || s.px[i + s.w] == 0
                    if (edge) c else v
                }
            }
            // Un second liseré, dehors, pour que la couleur se voie même sur un petit appareil.
            val w = s.w + 2; val h = s.h + 2
            val out = IntArray(w * h)
            for (y in 0 until s.h) for (x in 0 until s.w) out[(y + 1) * w + x + 1] = px[y * s.w + x]
            for (y in 0 until h) for (x in 0 until w) if (out[y * w + x] == 0) {
                fun at(xx: Int, yy: Int) = xx in 1..s.w && yy in 1..s.h && px[(yy - 1) * s.w + xx - 1] != 0
                if (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1)) out[y * w + x] = SfPal.BLACK
            }
            SfSprite(w, h, out).also { set[weapon] = it }
        }
    }

    private fun icon(rows: Array<String>, c: Int, shadow: Int): SfSprite {
        val px = IntArray(7 * 7)
        for (y in 0 until 5) for (x in 0 until 5) if (rows[y][x] == '#') {
            px[(y + 2) * 7 + x + 2] = shadow; px[(y + 1) * 7 + x + 1] = c
        }
        for (y in 0 until 5) for (x in 0 until 5) if (rows[y][x] == '#') px[(y + 1) * 7 + x + 1] = c
        return SfSprite(7, 7, px)
    }

    private fun gem(ramp: String, rows: Array<String>): SfSprite {
        val r = SfPal.RAMPS.getValue(ramp)
        val size = 15; val c = 7
        val px = IntArray(size * size)
        for (y in 0 until size) for (x in 0 until size) {
            val d = abs(x - c) + abs(y - c)
            px[y * size + x] = when {
                d > 7 -> 0
                d == 7 -> SfPal.BLACK
                d == 6 -> SfPal.of(r[if (y < c) 3 else 0])
                // Les facettes : la moitié haute-gauche prend la lumière.
                else -> SfPal.of(r[if (x + y < 2 * c - 1) 2 else 1])
            }
        }
        px[3 * size + 6] = SfPal.WHITE; px[4 * size + 5] = SfPal.WHITE
        for (y in 0 until 5) for (x in 0 until 5) if (rows[y][x] == '#') {
            px[(y + 6) * size + x + 6] = SfPal.of(r[0]); px[(y + 5) * size + x + 5] = SfPal.WHITE
        }
        for (y in 0 until 5) for (x in 0 until 5) if (rows[y][x] == '#') px[(y + 5) * size + x + 5] = SfPal.WHITE
        return SfSprite(size, size, px)
    }

    private fun diamond(r: Int, ramp: String): SfSprite {
        val w = r * 2 + 1; val h = r * 2 + 3
        val px = IntArray(w * h)
        val cy = h / 2
        for (y in 0 until h) for (x in 0 until w) {
            val d = abs(x - r) * (h - 1) / 2f / r + abs(y - cy)
            px[y * w + x] = when { d > cy + .5f -> 0; d > cy - .6f -> SfPal.of(ramp[0]); d > cy - 1.6f -> SfPal.of(ramp[1]); d > cy - 2.8f -> SfPal.of(ramp[2]); else -> SfPal.of(ramp[3]) }
        }
        return SfSprite(w, h, px)
    }

    private fun star(diagonal: Boolean): SfSprite {
        val n = 9; val c = 4
        val px = IntArray(n * n)
        for (y in 0 until n) for (x in 0 until n) {
            val dx = x - c; val dy = y - c
            val arm = if (diagonal) abs(dx) == abs(dy) else dx == 0 || dy == 0
            val d = maxOf(abs(dx), abs(dy))
            px[y * n + x] = when {
                d <= 1 && abs(dx) + abs(dy) <= 1 -> SfPal.WHITE
                arm && d <= 2 -> SfPal.CREAM
                arm && d <= 3 -> SfPal.YELLOW
                arm && d == 4 && !diagonal -> SfPal.ORANGE
                d == 1 -> SfPal.YELLOW
                else -> 0
            }
        }
        return SfSprite(n, n, px)
    }

    /**
     * Les balles ennemies : un disque à liseré sombre, couronne vive et cœur blanc, en deux images
     * qui pulsent. Rangées par famille [SfWorld.B_PINK]… ; la lisibilité prime sur tout le reste.
     * Elles sont toutes de couleur chaude (rose, orange, rouge, jaune, violet) : ce qui est froid
     * (bleu, vert, sarcelle) appartient au joueur ou se ramasse.
     */
    val orbs: Array<Array<SfSprite>> = arrayOf(
        orbPair(7, "7", "o", "6"), orbPair(9, "8", "a", "c"), orbPair(13, "7", "9", "c"),
        orbPair(7, "9", "b", "6"), orbPair(9, "l", "n", "6")
    )

    /** Astéroïdes : trois tailles, deux formes chacune. */
    val rocks: Array<Array<SfSprite>> = Array(3) { size -> Array(2) { v -> rock(intArrayOf(23, 14, 8)[size], 900 + size * 10 + v) } }

    /** Flamme de réacteur du joueur (deux images) : la seule animation dessinée à la main dans le code. */
    var flame = arrayOf(flame(5, "hjk"), flame(3, "hjk")); private set

    private fun orbPair(size: Int, dark: String, mid: String, core: String) =
        arrayOf(orb(size, dark, mid, core, 0f), orb(size, dark, mid, core, .8f))

    private fun orb(size: Int, dark: String, mid: String, core: String, pulse: Float): SfSprite {
        val px = IntArray(size * size)
        val c = (size - 1) / 2f; val r = size / 2f
        for (y in 0 until size) for (x in 0 until size) {
            val d = sqrt((x - c) * (x - c) + (y - c) * (y - c))
            px[y * size + x] = when {
                d > r - .2f -> 0
                d > r - 1.3f -> SfPal.of(dark[0])
                d > r - 2.4f - pulse -> SfPal.of(mid[0])
                else -> SfPal.of(core[0])
            }
        }
        return SfSprite(size, size, px)
    }

    private fun rock(radius: Int, seed: Int): SfSprite {
        val rnd = Random(seed)
        val lobes = FloatArray(12) { .78f + rnd.nextFloat() * .3f }
        val size = radius * 2 + 3
        val px = IntArray(size * size)
        val c = size / 2f
        fun edge(a: Float): Float {
            val u = (a / (2 * PI.toFloat()) + 1f) % 1f * lobes.size
            val i = u.toInt() % lobes.size; val f = u - u.toInt()
            return radius * (lobes[i] * (1 - f) + lobes[(i + 1) % lobes.size] * f)
        }
        val craters = List(2 + radius / 6) { Triple((rnd.nextFloat() - .5f) * radius, (rnd.nextFloat() - .5f) * radius, 1.5f + rnd.nextFloat() * radius * .18f) }
        val ramp = "pqrs"
        for (y in 0 until size) for (x in 0 until size) {
            val dx = x - c; val dy = y - c
            val d = sqrt(dx * dx + dy * dy); val e = edge(atan2(dy, dx))
            if (d > e) continue
            // Lumière en haut à gauche : le ton suit la position dans le disque, tramé aux transitions.
            var light = .55f - (dx + dy) / (2.2f * radius) - if (d > e - 1.6f && dx + dy > 0) .3f else 0f
            for ((cx, cy, cr) in craters) {
                val q = sqrt((dx - cx) * (dx - cx) + (dy - cy) * (dy - cy))
                if (q < cr) light -= .3f else if (q < cr + 1f && dx - cx + dy - cy > 0) light += .22f
            }
            val t = (light * 4f + (if ((x + y) and 1 == 0) .25f else -.25f)).toInt().coerceIn(0, 3)
            px[y * size + x] = if (d > e - 1f) SfPal.BLACK else SfPal.of(ramp[t])
        }
        return SfSprite(size, size, px)
    }

    private fun flame(length: Int, ramp: String): SfSprite {
        val px = IntArray(3 * 6)
        val edge = SfPal.of(ramp[1])
        for (y in 0 until length) {
            val c = when { y < length / 2 -> SfPal.WHITE; y < length - 1 -> SfPal.of(ramp[2]); else -> edge }
            if (y < length - 1) { px[y * 3] = edge; px[y * 3 + 2] = edge }
            px[y * 3 + 1] = c
        }
        return SfSprite(3, 6, px)
    }

    /** Une forme de vaisseau : ses cinq images par niveau d'arme, ses nacelles, son prix, sa condition. */
    class Hull(val name: SfText, val sprites: Array<String>, val pods: IntArray, val price: Int, val lock: Int = 0)

    /** Une livrée : couleurs de coque, d'accent, de verrière et de flamme, son prix en cristaux, sa condition. */
    class Skin(val name: SfText, val hull: String, val accent: String, val glass: String, val flame: String, val price: Int,
               val lock: Int = 0, val rainbow: Boolean = false)

    companion object {
        val FACTIONS = arrayOf("", "_steam", "_flora", "_bio", "_hell", "_cyber")
        /** Le peuple de chaque mission, dans l'ordre. */
        val MISSION_FACTIONS = arrayOf("", "_steam", "*", "_flora", "_bio", "_hell", "_cyber", "*", "_cyber", "_bio", "_steam", "*", "*", "*")

        /** Les couleurs des éclats du prisme, du rouge au violet. */
        val RAINBOW_COLORS = intArrayOf(SfPal.RED, SfPal.ORANGE, SfPal.YELLOW, SfPal.LIME, SfPal.CYAN, SfPal.SKY, SfPal.VIOLET)
        /** Le dégradé de chaque gemme, dans l'ordre des armes. */
        private val GEM_RAMPS = arrayOf("fire", "blue", "green", "teal", "ice", "purple", "sun", "white")
        /** Les icônes des armes : mitraille, laser, missiles, onde, foudre, prisme, nova, lames. */
        private val ICONS = arrayOf(
            arrayOf("#.#.#", "#.#.#", ".###.", "..#..", "..#.."),
            arrayOf("..#..", ".###.", ".###.", ".###.", "..#.."),
            arrayOf("..###", "...##", "..#.#", ".#...", "#...."),
            arrayOf(".###.", "#...#", ".###.", "#...#", "....."),
            arrayOf("...##", "..##.", ".###.", ".##..", "##..."),
            arrayOf("..#..", ".#.#.", ".#.#.", "#...#", "#####"),
            arrayOf("..#..", "#.#.#", ".###.", "#.#.#", "..#.."),
            arrayOf(".##..", "#...#", "#...#", "#...#", "..##.")
        )

        /** Ce qui reste caché au hangar tant que toutes les missions ne sont pas finies, ou toutes au rang A. */
        const val LOCK_CLEAR = 1; const val LOCK_RANK = 2
        private val RAINBOW = arrayOf("red", "fire", "gold", "green", "teal", "blue", "purple", "rose")
        private fun three(n: String) = arrayOf(n + "1", n + "1", n + "2", n + "2", n + "3")
        private val NO_PODS = IntArray(5)

        val HULLS = arrayOf(
            Hull(SfText.HULL_1, Array(5) { "player${it + 1}" }, intArrayOf(0, 0, 0, 10, 9), 0),
            Hull(SfText.HULL_2, three("raptor"), intArrayOf(0, 0, 0, 0, 10), 4000),
            Hull(SfText.HULL_3, three("lance"), NO_PODS, 6000),
            Hull(SfText.HULL_4, three("bastion"), intArrayOf(0, 0, 0, 0, 13), 9000),
            Hull(SfText.HULL_5, three("saucer"), NO_PODS, 15000, LOCK_CLEAR)
        )

        val SKINS = arrayOf(
            Skin(SfText.SKIN_1, "white", "blue", "teal", "hjk", 0),
            Skin(SfText.SKIN_2, "red", "gold", "teal", "9ab", 600),
            Skin(SfText.SKIN_3, "green", "gold", "red", "efg", 600),
            Skin(SfText.SKIN_9, "brown", "gold", "teal", "9ab", 600),
            Skin(SfText.SKIN_4, "purple", "teal", "gold", "nov", 2000),
            Skin(SfText.SKIN_5, "steel", "red", "fire", "89a", 2000),
            Skin(SfText.SKIN_10, "blue", "teal", "gold", "uvk", 2000),
            Skin(SfText.SKIN_6, "ice", "purple", "white", "jk6", 2000),
            Skin(SfText.SKIN_7, "moss", "green", "green", "efg", 2000),
            Skin(SfText.SKIN_11, "rose", "purple", "gold", "mno", 2000),
            Skin(SfText.SKIN_12, "dark", "purple", "fire", "lmn", 10000),
            Skin(SfText.SKIN_8, "gold", "white", "blue", "abc", 10000),
            Skin(SfText.SKIN_13, "white", "red", "teal", "k6c", 10000, LOCK_RANK, true)
        )

        /** Indice (0 à 15) de l'image tournée la plus proche d'une direction de déplacement. */
        fun dir16(vx: Float, vy: Float): Int = (((atan2(vx, -vy) / (PI / 8)).roundToInt() % 16) + 16) % 16

        /**
         * Une explosion en pixels : un disque qui gonfle en passant du blanc au rouge, puis se creuse
         * depuis un bord. [t] va de 0 à 1.
         */
        fun explosion(s: SfScreen, x: Float, y: Float, radius: Float, t: Float) {
            val r = radius * (.35f + .65f * sqrt(t.coerceIn(0f, 1f)))
            val color = when { t < .12f -> SfPal.WHITE; t < .3f -> SfPal.CREAM; t < .48f -> SfPal.YELLOW
                t < .66f -> SfPal.ORANGE; t < .82f -> SfPal.FLAME; else -> SfPal.MAROON }
            val core = when { t < .12f -> SfPal.WHITE; t < .3f -> SfPal.WHITE; t < .6f -> SfPal.CREAM; else -> color }
            // Le trou part d'en bas à droite et mange le disque : la fumée qui se dissipe.
            val k = ((t - .4f) / .6f).coerceIn(0f, 1f)
            val hole = if (t > .4f) r * (.15f + 1.1f * k) else 0f
            val hx = r * .35f * (1 - k); val hy = r * .35f * (1 - k)
            val ix = x.roundToInt(); val iy = y.roundToInt(); val ir = r.toInt() + 1
            for (dy in -ir..ir) for (dx in -ir..ir) {
                val d2 = dx * dx + dy * dy
                if (d2 > r * r) continue
                if (hole > 0f && (dx - hx) * (dx - hx) + (dy - hy) * (dy - hy) < hole * hole) continue
                val inner = (dx + r * .12f) * (dx + r * .12f) + (dy + r * .12f) * (dy + r * .12f) < r * r * .3f
                s.px(ix + dx, iy + dy, if (inner) core else color)
            }
        }

        fun angle(dx: Float, dy: Float) = atan2(dy, dx)
        fun cosf(a: Float) = cos(a)
        fun sinf(a: Float) = sin(a)
    }
}
