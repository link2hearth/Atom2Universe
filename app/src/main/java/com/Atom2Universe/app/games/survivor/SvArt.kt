package com.Atom2Universe.app.games.survivor

import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSprite
import com.Atom2Universe.app.games.pixel.PxSheet
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Toutes les images du jeu : la planche ([sheet] réunit le héros, ses armes et le bestiaire),
 * les corps prêts à dessiner, le sol de chaque boucle.
 */
class SvArt(val sheet: PxSheet, looks: List<SvLook>, private val propNames: Map<String, List<String>>) {
    private val looks = looks.associateBy { it.id }
    private val bodies = HashMap<String, SvBody>()
    private val tints = HashMap<SvBody, IntArray>()

    val hero = SvBody(HERO, Array(HERO.parts.size) { sheet[HERO.parts[it].sprite] })
    val weapons: Array<Array<PxSprite>> = Array(SvWeapon.ALL.size) { sheet.rotations(WEAPON_SPRITES[it]) }
    /** L'arme pointée vers le haut, pour les menus. */
    val weaponIcon: Array<PxSprite> = Array(SvWeapon.ALL.size) { double(weapons[it][0]) }
    val elements: Array<PxSprite> = Array(SvElement.entries.size) { sheet["el_" + SvElement.entries[it].name.lowercase()] }
    val bonuses: Array<PxSprite> = Array(SvBonus.entries.size) { sheet["bonus_" + SvBonus.entries[it].name.lowercase()] }
    val shard = sheet["shard"]
    val shardBig = sheet["shard_big"]
    val heart = sheet["heart"]
    val iconDash = sheet["icon_dash"]

    /** Les projectiles ennemis : un disque à liseré sombre et cœur blanc, en deux images qui pulsent. */
    val orbs: Array<PxSprite> = arrayOf(orb(7, 0f), orb(7, .8f))
    val orbsBig: Array<PxSprite> = arrayOf(orb(11, 0f), orb(11, .8f))

    /** Vrai si l'espèce existe dans le bestiaire avec tous ses sprites. */
    fun has(id: String): Boolean = looks[id]?.parts?.all { sheet.find(it.sprite) != null } == true

    /** Le corps d'une espèce, à l'échelle 1 ou 2. Une espèce absente du bestiaire reçoit un corps de secours. */
    fun body(id: String, scale: Int = 1): SvBody = bodies.getOrPut("$id#$scale") {
        val look = looks[id]?.takeIf { has(id) } ?: FALLBACK
        val sprites = Array(look.parts.size) { i -> (sheet.find(look.parts[i].sprite) ?: blob).let { if (scale == 2) double(it) else it } }
        SvBody(look, sprites, scale)
    }

    private val blob: PxSprite = orb(13, 0f)

    /** Trois couleurs prises sur le corps : celles des éclats qui volent quand la créature meurt. */
    fun tint(body: SvBody): IntArray = tints.getOrPut(body) {
        val count = HashMap<Int, Int>()
        for (s in body.sprites) for (c in s.px) if (c != 0 && c != PxPal.BLACK) count[c] = (count[c] ?: 0) + 1
        val top = count.entries.sortedByDescending { it.value }.map { it.key }
        IntArray(3) { top.getOrElse(it) { top.firstOrNull() ?: PxPal.WHITE } }
    }

    /** Le décor au sol d'une boucle. */
    fun props(theme: SvTheme): Array<PxSprite> = (propNames[theme.id] ?: emptyList()).mapNotNull { sheet.find(it) }.toTypedArray()

    // ── Sol ──────────────────────────────────────────────────────────────────────────────────

    /** La dalle de sol d'une boucle : [TILE] pixels de côté, qui se répète sans raccord visible. */
    fun ground(theme: SvTheme): IntArray {
        val base = theme.ground[0]; val dark = theme.ground[1]; val light = theme.ground[2]; val detail = theme.ground[3]
        val t = IntArray(TILE * TILE)
        val seed = theme.id.hashCode()
        fun put(x: Int, y: Int, c: Int) { t[Math.floorMod(y, TILE) * TILE + Math.floorMod(x, TILE)] = c }
        for (y in 0 until TILE) for (x in 0 until TILE) {
            val n = noise(x, y, 12, seed); val m = noise(x, y, 24, seed + 77)
            t[y * TILE + x] = when (theme.pattern) {
                // Dalles en quinconce, joints sombres, quelques dalles plus claires.
                1 -> {
                    val row = y / 16; val sx = x + if (row % 2 == 0) 0 else 12
                    val slab = hash(Math.floorMod(sx, TILE) / 24, row, seed)
                    if (y % 16 == 0 || Math.floorMod(sx, 24) == 0) dark else if (slab % 5 == 0) light else base
                }
                // Roche sombre parcourue de fissures qui rougeoient.
                2 -> if (abs(m - .5f) < .018f) detail else if (abs(m - .5f) < .05f) dark else if (n > .66f) light else base
                // Sable ridé par le courant.
                3 -> if (sin((y + 5f * sin(x * 2f * PI.toFloat() / TILE * 2f)) * 2f * PI.toFloat() / 12f) > .86f) light else if (n < .3f) dark else base
                // Damier de sucre.
                5 -> if (((x / 24) + (y / 24)) % 2 == 0) base else light
                // Nuit du néant : des nappes tramées.
                6 -> if (m > .66f) light else if (m < .3f) dark else base
                // Herbe et sous-bois : trois tons en nappes.
                else -> if (n < .32f) dark else if (m > .72f) light else base
            }
        }
        // Détails clairsemés : brins d'herbe, bulles, vermicelles, étoiles.
        for (i in 0 until 46) {
            val x = hash(i, 1, seed) % TILE; val y = hash(i, 2, seed) % TILE; val k = hash(i, 3, seed) % 6
            when (theme.pattern) {
                0, 4 -> if (k < 4) { put(x, y, light); put(x + 1, y - 1, light); put(x - 1, y - 1, light) } else put(x, y, detail)
                1 -> if (k < 3) { put(x, y, dark); put(x + 1, y + 1, dark); put(x + 2, y + 1, dark) }
                2 -> if (k < 2) put(x, y, detail)
                3 -> if (k < 3) { put(x, y, detail); put(x + 1, y, light) } else put(x, y, light)
                5 -> { val c = intArrayOf(detail, PxPal.WHITE, PxPal.YELLOW, PxPal.SKY, PxPal.PURPLE, PxPal.CREAM)[k]; put(x, y, c); put(x + 1, y + if (k % 2 == 0) 0 else 1, c) }
                6 -> put(x, y, if (k == 0) PxPal.WHITE else if (k < 3) detail else light)
            }
        }
        return t
    }

    private fun hash(x: Int, y: Int, seed: Int): Int {
        var h = x * 374761393 + y * 668265263 + seed * 1274126177
        h = (h xor (h ushr 13)) * 1274126177
        return (h xor (h ushr 16)) and 0x7fffffff
    }

    /** Bruit doux de 0 à 1, périodique sur la dalle ; [cell] : taille des nappes. */
    private fun noise(x: Int, y: Int, cell: Int, seed: Int): Float {
        val n = TILE / cell
        val gx = x / cell; val gy = y / cell
        val fx = (x % cell) / cell.toFloat(); val fy = (y % cell) / cell.toFloat()
        fun v(i: Int, j: Int) = (hash(Math.floorMod(i, n), Math.floorMod(j, n), seed) % 1000) / 1000f
        val ux = fx * fx * (3 - 2 * fx); val uy = fy * fy * (3 - 2 * fy)
        val a = v(gx, gy) + (v(gx + 1, gy) - v(gx, gy)) * ux
        val b = v(gx, gy + 1) + (v(gx + 1, gy + 1) - v(gx, gy + 1)) * ux
        return a + (b - a) * uy
    }

    private fun orb(size: Int, pulse: Float): PxSprite {
        val px = IntArray(size * size)
        val c = (size - 1) / 2f; val r = size / 2f
        for (y in 0 until size) for (x in 0 until size) {
            val d = kotlin.math.sqrt((x - c) * (x - c) + (y - c) * (y - c))
            px[y * size + x] = when {
                d > r - .2f -> 0
                d > r - 1.3f -> PxPal.BLACK
                d > r - 2.4f - pulse -> PxPal.RED
                d > r - 3.3f - pulse -> PxPal.PINK
                else -> PxPal.WHITE
            }
        }
        return PxSprite(size, size, px)
    }

    companion object {
        const val TILE = 96

        /** Charge la planche entière ; [read] rend le texte d'un fichier d'`assets`. */
        fun load(read: (String) -> String): SvArt {
            val text = listOf("personnages/survivor_heros.txt", "personnages/survivor_ennemis_a.txt", "personnages/survivor_ennemis_b.txt").joinToString("\n\n") { read("pixel/$it") }
            return SvArt(PxSheet(text), SvFoesA.looks + SvFoesB.looks, SvFoesA.props + SvFoesB.props)
        }
        private val WEAPON_SPRITES = arrayOf("w_blaster", "w_flame", "w_frost", "w_arc", "w_cannon", "w_spore")

        /** Le héros : jambes en trois poses, corps par-dessus. `mode` vaut 1 quand il marche. */
        val HERO = look("hero", 5f, "hero_legs_a@0,7", "hero_legs_b@0,7", "hero_legs_c@0,7", "hero_body@0,0") { p, a ->
            if (a.mode == 0) { p.hide(0); p.hide(1); p.move(3, 0f, if (a.bob(.6f) > .4f) 1f else 0f) }
            else {
                val w = a.walk(16f)
                if (w > .4f) { p.hide(1); p.hide(2) } else if (w < -.4f) { p.hide(0); p.hide(2); p.flip(1) } else { p.hide(0); p.hide(1) }
                p.move(3, 0f, if (abs(w) > .4f) -1f else 0f)
            }
            if (a.hurt > 0f) p.shift(-a.hurt * 2f, 0f)
        }

        /** Corps de secours d'une espèce que le bestiaire ne connaît pas : une boule. */
        private val FALLBACK = look("fallback", 6f, "?@0,0") { p, a -> p.lift(abs(sin(a.stride * .2f)) * 3f) }

        /** Indice (0 à 15) de l'image tournée la plus proche d'une direction. */
        fun dir16(vx: Float, vy: Float): Int = (((atan2(vx, -vy) / (PI / 8)).roundToInt() % 16) + 16) % 16

        /** Double une image en arrondissant ses diagonales (« EPX ») : c'est ainsi que naissent les élites. */
        fun double(s: PxSprite): PxSprite {
            val w = s.w; val h = s.h
            val out = IntArray(w * 2 * h * 2)
            fun at(x: Int, y: Int) = if (x in 0 until w && y in 0 until h) s.px[y * w + x] else 0
            for (y in 0 until h) for (x in 0 until w) {
                val p = at(x, y); val a = at(x, y - 1); val b = at(x + 1, y); val c = at(x - 1, y); val d = at(x, y + 1)
                val o = y * 2 * w * 2 + x * 2
                out[o] = if (c == a && c != d && a != b) a else p
                out[o + 1] = if (a == b && a != c && b != d) b else p
                out[o + w * 2] = if (d == c && d != b && c != a) c else p
                out[o + w * 2 + 1] = if (b == d && b != a && d != c) d else p
            }
            return PxSprite(w * 2, h * 2, out)
        }

        /** La même dalle, assombrie : couleurs multipliées par [k] (de 0 à 1). */
        fun dim(tile: IntArray, k: Float): IntArray = IntArray(tile.size) { i ->
            val c = tile[i]
            (0xFF shl 24) or (((c shr 16 and 255) * k).toInt() shl 16) or (((c shr 8 and 255) * k).toInt() shl 8) or ((c and 255) * k).toInt()
        }

        /**
         * Une ombre tramée posée au sol : une ellipse dont un pixel sur deux est assombri.
         * [phase] : parité de la caméra, pour que la trame reste collée au sol quand l'écran défile.
         */
        fun shadow(s: PxScreen, cx: Float, cy: Float, halfW: Float, color: Int, phase: Int = 0) {
            val hw = halfW.roundToInt().coerceAtLeast(2); val hh = (hw / 2.6f).roundToInt().coerceAtLeast(1)
            val ix = cx.roundToInt(); val iy = cy.roundToInt()
            for (dy in -hh..hh) {
                val span = (hw * kotlin.math.sqrt(1f - (dy * dy).toFloat() / (hh * hh + .5f))).toInt()
                for (dx in -span..span) if ((ix + dx + iy + dy + phase) and 1 == 0) s.px(ix + dx, iy + dy, color)
            }
        }
    }
}
