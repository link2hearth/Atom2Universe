package com.Atom2Universe.app.games.roguelike

import com.Atom2Universe.app.games.spacefight.SfPal
import com.Atom2Universe.app.games.spacefight.SfScreen
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Les sols et les murs du Donjon, fabriqués en code dans la palette du jeu (la même que Space
 * Fight et Survivor). Chaque région a son sol (une grande dalle de 96 px qui se répète sans
 * raccord) et, à l'intérieur, ses murs vus en trois-quarts : une face avant quand on voit le pied
 * du mur, un dessus sombre sinon. En plein air les « murs » sont des obstacles dessinés à la main
 * (arbres, tombes, tentes…) posés sur le sol.
 */
internal class DgGround(val theme: DungeonTheme) {
    private val look = LOOKS.getValue(theme)
    val indoor = look.wall != Wall.NONE
    /** La dalle de sol, [FLOOR] pixels de côté, et sa version dans la pénombre (déjà vue, plus en vue). */
    val floor = IntArray(FLOOR * FLOOR)
    val floorDim: IntArray
    /** Les faces avant de mur ([VARIANTS] variantes de [TILE] px), vides en plein air. */
    val face: Array<IntArray>
    val faceDim: Array<IntArray>
    val roof: Int = SfPal.of(look.roof)
    val roofRim: Int = SfPal.of(look.w[0])
    /** Les noms de sprites des obstacles de plein air. */
    val obstacles: List<String> = look.obstacles

    init {
        val seed = theme.ordinal * 7919 + 13
        paintFloor(seed)
        floorDim = dim(floor)
        face = if (indoor) Array(VARIANTS) { paintFace(it, seed + it * 31) } else emptyArray()
        faceDim = Array(face.size) { dim(face[it]) }
    }

    private fun c(ch: Char) = SfPal.of(ch)

    // ── Sols ─────────────────────────────────────────────────────────────────────────────────

    private fun paintFloor(seed: Int) {
        val base = c(look.f[0]); val dark = c(look.f[1]); val light = c(look.f[2]); val detail = c(look.f[3])
        val t = floor
        fun put(x: Int, y: Int, col: Int) { t[Math.floorMod(y, FLOOR) * FLOOR + Math.floorMod(x, FLOOR)] = col }
        for (y in 0 until FLOOR) for (x in 0 until FLOOR) {
            val n = noise(x, y, 12, seed); val m = noise(x, y, 24, seed + 77)
            t[y * FLOOR + x] = when (look.floor) {
                // Dalles en quinconce : joints sombres, arête haute claire, quelques dalles usées.
                Floor.SLABS -> {
                    val row = y / 16; val sx = x + if (row % 2 == 0) 0 else 12
                    val slab = hash(Math.floorMod(sx, FLOOR) / 24, row, seed)
                    when {
                        y % 16 == 0 || Math.floorMod(sx, 24) == 0 -> dark
                        y % 16 == 1 && slab % 3 != 0 -> light
                        slab % 7 == 0 -> light
                        else -> base
                    }
                }
                // Planches horizontales : rainures, abouts décalés, veines.
                Floor.PLANKS -> {
                    val row = y / 8; val shift = (row * 37) % 48
                    val bx = Math.floorMod(x + shift, 48)
                    val board = hash(Math.floorMod(x + shift, FLOOR) / 48, row, seed)
                    when {
                        y % 8 == 0 -> dark
                        bx == 0 -> dark
                        y % 8 == 1 -> light
                        (bx == 3 || bx == 44) && y % 8 == 4 -> dark
                        board % 4 == 0 && y % 8 == 5 && bx in 10..30 -> dark
                        board % 5 == 0 -> light
                        else -> base
                    }
                }
                // Plaques de métal rivetées, une case par plaque.
                Floor.PLATES -> {
                    val px = x % 32; val py = y % 32
                    val plate = hash(x / 32, y / 32, seed)
                    when {
                        px == 0 || py == 0 -> dark
                        px == 1 || py == 1 -> light
                        (px == 4 || px == 28) && (py == 4 || py == 28) -> dark
                        plate % 3 == 0 && py in 14..17 && px in 8..24 -> if (py == 14 || py == 17) dark else detail
                        plate % 3 == 1 && (px + py) % 8 == 0 && px in 6..26 && py in 6..26 -> dark
                        else -> base
                    }
                }
                // Carrelage en damier de 16 px.
                Floor.CHECKER -> {
                    val px = x % 16; val py = y % 16
                    val odd = ((x / 16) + (y / 16)) % 2 == 0
                    when {
                        px == 0 || py == 0 -> dark
                        odd -> if (px == 1 || py == 1) c('6') else light
                        else -> base
                    }
                }
                // Herbe : trois tons en nappes.
                Floor.GRASS -> if (n < .3f) dark else if (m > .7f) light else base
                // Terre battue : nappes sombres, zones tassées plus claires.
                Floor.DIRT -> if (m < .28f) dark else if (n > .72f) light else base
            }
        }
        // Détails clairsemés : touffes, cailloux, brins.
        for (i in 0 until 54) {
            val x = hash(i, 1, seed) % FLOOR; val y = hash(i, 2, seed) % FLOOR; val k = hash(i, 3, seed) % 6
            when (look.floor) {
                Floor.GRASS -> if (k < 4) { put(x, y, light); put(x + 1, y - 1, light); put(x - 1, y - 1, light) }
                    else if (k == 4) { put(x, y, detail); put(x + 1, y, detail) } else put(x, y, dark)
                Floor.DIRT -> if (k < 3) { put(x, y, dark); put(x + 1, y, dark); put(x, y - 1, light) } else if (k == 3) { put(x, y, detail); put(x + 1, y, detail) }
                Floor.SLABS -> if (k < 2) { put(x, y, dark); put(x + 1, y + 1, dark); put(x + 2, y + 1, dark) } else if (k == 2) put(x, y, detail)
                Floor.PLANKS -> if (k == 0) put(x, y, dark)
                else -> Unit
            }
        }
    }

    // ── Murs ─────────────────────────────────────────────────────────────────────────────────

    /** La face avant d'un mur : 8 px de dessus, puis la paroi, plus sombre au pied. */
    private fun paintFace(variant: Int, seed: Int): IntArray {
        val dark = c(look.w[0]); val mid = c(look.w[1]); val light = c(look.w[2]); val cap = c(look.w[3])
        val t = IntArray(TILE * TILE)
        fun put(x: Int, y: Int, col: Int) { if (x in 0 until TILE && y in 0 until TILE) t[y * TILE + x] = col }
        fun box(x: Int, y: Int, w: Int, h: Int, col: Int) { for (yy in y until y + h) for (xx in x until x + w) put(xx, yy, col) }
        // Le dessus du mur, bordé d'un trait clair.
        box(0, 0, TILE, CAP, roof); box(0, CAP - 2, TILE, 1, cap); box(0, CAP - 1, TILE, 1, SfPal.BLACK)
        val top = CAP; val h = TILE - CAP
        when (look.wall) {
            Wall.BRICKS -> for (y in 0 until h) for (x in 0 until TILE) {
                val row = y / 8; val sx = x + if (row % 2 == 0) 0 else 8
                val brick = hash(sx / 16, row, seed)
                put(x, top + y, when {
                    y % 8 == 7 || sx % 16 == 0 -> dark
                    y % 8 == 0 -> light
                    brick % 5 == 0 -> light
                    brick % 7 == 0 -> dark
                    else -> mid
                })
            }
            Wall.ROCK -> for (y in 0 until h) for (x in 0 until TILE) {
                val n = noise32(x, y, 8, seed); val m = noise32(x, y, 16, seed + 5)
                put(x, top + y, if (abs(m - .5f) < .04f) dark else if (n > .64f) light else if (n < .3f) dark else mid)
            }
            Wall.BOOKS -> {
                box(0, top, TILE, h, dark)
                for (shelf in 0 until 2) {
                    val sy = top + 1 + shelf * 12
                    var x = 1
                    while (x < TILE - 1) {
                        val k = hash(x, shelf, seed)
                        val w = 2 + k % 2; val bh = 7 + (k / 3) % 4
                        val col = c(BOOKS[(k / 7) % BOOKS.length])
                        box(x, sy + 10 - bh, w, bh, col); put(x, sy + 10 - bh, c('6')); if (bh > 8) put(x, sy + 5, c('b'))
                        x += w + if (k % 5 == 0) 2 else 1
                    }
                    box(0, sy + 10, TILE, 2, mid); box(0, sy + 10, TILE, 1, light)
                }
            }
            Wall.PANELS -> {
                box(0, top, TILE, h, mid)
                box(0, top, TILE, 1, light); box(0, top, 1, h, dark); box(TILE - 1, top, 1, h, dark)
                box(3, top + 3, TILE - 6, h - 8, dark); box(4, top + 4, TILE - 8, h - 10, mid); box(4, top + 4, TILE - 8, 1, light)
                when (variant) {
                    0 -> { box(8, top + 9, 16, 2, c('u')); box(8, top + 9, 16, 1, c('v')) }
                    1 -> for (i in 0 until 4) box(8, top + 7 + i * 3, 16, 1, dark)
                    2 -> { box(13, top + 7, 6, 6, dark); box(14, top + 8, 4, 4, c('j')); put(14, top + 8, c('k')) }
                    else -> { put(7, top + 7, light); put(24, top + 7, light); put(7, top + 14, light); put(24, top + 14, light) }
                }
            }
            Wall.TIMBER -> {
                box(0, top, TILE, h, mid)
                for (i in 0 until 24) put(hash(i, 1, seed) % TILE, top + hash(i, 2, seed) % h, light)
                box(0, top, 3, h, dark); box(TILE - 3, top, 3, h, dark); box(0, top, TILE, 3, dark); box(0, top + h - 4, TILE, 2, dark)
                box(1, top, 1, h, cap); box(TILE - 2, top, 1, h, cap); box(0, top + 1, TILE, 1, cap)
                if (variant % 2 == 1) for (i in 0 until 16) { box(4 + i, top + 4 + i, 3, 1, dark) }
                if (variant == 2) { box(11, top + 7, 10, 9, dark); box(12, top + 8, 8, 7, c('b')); box(15, top + 8, 1, 7, dark); box(12, top + 11, 8, 1, dark) }
            }
            Wall.WOOD -> for (y in 0 until h) for (x in 0 until TILE) {
                val board = hash(x / 8, 0, seed)
                put(x, top + y, when {
                    x % 8 == 0 -> dark
                    x % 8 == 1 -> light
                    y == 4 || y == h - 6 -> dark
                    (y == 5 || y == h - 5) && x % 8 == 4 -> c('4')
                    board % 3 == 0 && (y + x / 8 * 5) % 11 == 0 -> dark
                    else -> mid
                })
            }
            Wall.NONE -> Unit
        }
        // Variantes : mousse, fissure, anneau.
        if (look.wall == Wall.BRICKS || look.wall == Wall.ROCK) when (variant) {
            1 -> { var x = 10 + seed % 8; for (y in top + 3 until top + h - 4) { put(x, y, SfPal.BLACK); if (hash(y, 3, seed) % 3 == 0) x += if (hash(y, 4, seed) % 2 == 0) 1 else -1 } }
            2 -> if (look.moss != '.') for (i in 0 until 14) { val x = hash(i, 5, seed) % TILE; val y = top + hash(i, 6, seed) % 9; put(x, y, c(look.moss)); put(x + 1, y, c(look.moss)); put(x, y + 1, c(look.moss)) }
            3 -> if (look.wall == Wall.ROCK) { box(5, top, 4, h, c('p')); box(6, top, 1, h, c('q')); box(23, top, 4, h, c('p')); box(24, top, 1, h, c('q')); box(3, top + 2, 26, 4, c('p')); box(3, top + 2, 26, 1, c('q')) }
            else -> Unit
        }
        // Le pied du mur dans l'ombre.
        for (x in 0 until TILE) { t[(TILE - 1) * TILE + x] = SfPal.BLACK; val i = (TILE - 2) * TILE + x; t[i] = shadeOf(t[i]) }
        return t
    }

    companion object {
        const val TILE = 32
        const val FLOOR = 96
        const val VARIANTS = 4
        const val CAP = 8
        /** L'assombrissement des cases déjà vues mais plus en vue. */
        const val DIM = .42f
        private const val BOOKS = "8ieb9mju"

        private enum class Floor { SLABS, PLANKS, PLATES, CHECKER, GRASS, DIRT }
        private enum class Wall { NONE, BRICKS, ROCK, BOOKS, PANELS, TIMBER, WOOD }

        /** [f] : sol (base, sombre, clair, détail) ; [w] : mur (sombre, moyen, clair, arête). */
        private class Look(val floor: Floor, val f: String, val wall: Wall = Wall.NONE, val w: String = "1234",
            val roof: Char = '0', val moss: Char = '.', val obstacles: List<String> = emptyList())

        private fun obs(theme: String, n: Int) = List(n) { "ob_${theme}_$it" }

        private val LOOKS = mapOf(
            DungeonTheme.CEMETERY to Look(Floor.GRASS, "dted", obstacles = obs("cemetery", 4)),
            DungeonTheme.DUNGEON to Look(Floor.SLABS, "2134", Wall.BRICKS, "2345", '1', 'd'),
            DungeonTheme.FOREST to Look(Floor.GRASS, "edfb", obstacles = obs("forest", 4)),
            DungeonTheme.FIELDS to Look(Floor.DIRT, "rqsb", obstacles = obs("fields", 3)),
            DungeonTheme.BATTLEFIELD to Look(Floor.DIRT, "qpr7", obstacles = obs("battlefield", 3)),
            DungeonTheme.MINE to Look(Floor.DIRT, "qpr4", Wall.ROCK, "pqrs", '1'),
            DungeonTheme.LIBRARY to Look(Floor.PLANKS, "qpr7", Wall.BOOKS, "pqrs", 'p'),
            DungeonTheme.MONASTERY to Look(Floor.CHECKER, "4356", Wall.BRICKS, "3456", '2', 'e'),
            DungeonTheme.PIRATE to Look(Floor.PLANKS, "rqs4", Wall.WOOD, "pqrs", 'p'),
            DungeonTheme.INN to Look(Floor.PLANKS, "rqs4", Wall.TIMBER, "pscq", 'p'),
            DungeonTheme.SPACESHIP to Look(Floor.PLATES, "213u", Wall.PANELS, "2345", '1'),
            DungeonTheme.PIRATE_CABIN to Look(Floor.PLANKS, "qpr8", Wall.WOOD, "7qrs", 'p'),
            DungeonTheme.CRYPT to Look(Floor.SLABS, "h1i3", Wall.BRICKS, "1h34", '1', 't'),
            DungeonTheme.VILLAGE to Look(Floor.GRASS, "fegc", obstacles = obs("village", 3)),
            DungeonTheme.CAMP to Look(Floor.DIRT, "rqse", obstacles = obs("camp", 3)),
            DungeonTheme.MINE_DEPOT to Look(Floor.PLANKS, "qpr4", Wall.BRICKS, "2345", '1'),
            DungeonTheme.PORT to Look(Floor.PLANKS, "rqs4", obstacles = obs("port", 3)),
        )

        private val grounds = HashMap<DungeonTheme, DgGround>()
        fun of(theme: DungeonTheme): DgGround = grounds.getOrPut(theme) { DgGround(theme) }

        fun hash(x: Int, y: Int, seed: Int): Int {
            var h = x * 374761393 + y * 668265263 + seed * 1274126177
            h = (h xor (h ushr 13)) * 1274126177
            return (h xor (h ushr 16)) and 0x7fffffff
        }

        private fun smooth(gx: Int, gy: Int, fx: Float, fy: Float, n: Int, seed: Int): Float {
            fun v(i: Int, j: Int) = (hash(Math.floorMod(i, n), Math.floorMod(j, n), seed) % 1000) / 1000f
            val ux = fx * fx * (3 - 2 * fx); val uy = fy * fy * (3 - 2 * fy)
            val a = v(gx, gy) + (v(gx + 1, gy) - v(gx, gy)) * ux
            val b = v(gx, gy + 1) + (v(gx + 1, gy + 1) - v(gx, gy + 1)) * ux
            return a + (b - a) * uy
        }

        /** Bruit doux de 0 à 1, périodique sur la dalle de sol. */
        private fun noise(x: Int, y: Int, cell: Int, seed: Int) =
            smooth(x / cell, y / cell, (x % cell) / cell.toFloat(), (y % cell) / cell.toFloat(), FLOOR / cell, seed)
        /** Le même, périodique sur une case de mur. */
        private fun noise32(x: Int, y: Int, cell: Int, seed: Int) =
            smooth(x / cell, y / cell, (x % cell) / cell.toFloat(), (y % cell) / cell.toFloat(), TILE / cell, seed)

        fun scale(color: Int, k: Float): Int = (0xFF shl 24) or (((color shr 16 and 255) * k).toInt() shl 16) or
            (((color shr 8 and 255) * k).toInt() shl 8) or ((color and 255) * k).toInt()
        private fun shadeOf(color: Int) = scale(color, .6f)
        fun dim(tile: IntArray, k: Float = DIM): IntArray = IntArray(tile.size) { if (tile[it] == 0) 0 else scale(tile[it], k) }

        /** Recopie un rectangle d'une texture opaque vers l'écran. */
        fun blit(s: SfScreen, tex: IntArray, texW: Int, sx: Int, sy: Int, dx: Int, dy: Int, w: Int, h: Int) {
            val x0 = max(0, dx); val x1 = min(s.w, dx + w); if (x0 >= x1) return
            for (yy in max(0, dy) until min(s.h, dy + h))
                System.arraycopy(tex, (sy + yy - dy) * texW + sx + (x0 - dx), s.buf, yy * s.w + x0, x1 - x0)
        }

        /** Assombrit une zone de l'écran (ombre portée, voile) : couleurs multipliées par [k]. */
        fun darken(s: SfScreen, x: Int, y: Int, w: Int, h: Int, k: Float) {
            val x0 = max(0, x); val x1 = min(s.w, x + w)
            for (yy in max(0, y) until min(s.h, y + h)) for (i in yy * s.w + x0 until yy * s.w + x1) s.buf[i] = scale(s.buf[i], k)
        }

        /** L'eau d'un ruisseau : deux tons et des vaguelettes qui glissent avec [phase]. */
        fun water(s: SfScreen, dx: Int, dy: Int, wx: Int, wy: Int, phase: Float, horizontal: Boolean, dimmed: Boolean) {
            val deep = SfPal.of('i'); val mid = SfPal.of('j'); val foam = SfPal.of('k')
            for (y in 0 until TILE) {
                val sy = dy + y; if (sy < 0 || sy >= s.h) continue
                for (x in 0 until TILE) {
                    val sx = dx + x; if (sx < 0 || sx >= s.w) continue
                    val u = wx * TILE + x; val v = wy * TILE + y
                    val along = if (horizontal) u else v; val across = if (horizontal) v else u
                    val wave = sin((along + phase * 22f) * .26f + sin(across * .21f) * 1.6f)
                    val col = if (wave > .86f && across % 5 < 2) foam else if (sin(across * .39f + along * .05f) > .35f) mid else deep
                    s.buf[sy * s.w + sx] = if (dimmed) scale(col, DIM) else col
                }
            }
        }
    }
}
